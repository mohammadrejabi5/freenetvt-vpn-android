package ir.freenetvt.vpn

import android.content.Intent
import android.content.res.ColorStateList
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var tickerRunnable: Runnable? = null
    private var connectedSinceElapsed = 0L
    private var selectedProtocol = "OpenVPN"
    private var profilesCount = 0

    private lateinit var ringView: ConnectRingView
    private lateinit var ringLabel: TextView
    private lateinit var timerText: TextView
    private lateinit var statusText: TextView
    private lateinit var countryText: TextView
    private lateinit var pingText: TextView
    private lateinit var downloadText: TextView
    private lateinit var uploadText: TextView
    private lateinit var toggleButton: MaterialButton

    private enum class ConnectionState { IDLE, CONNECTING, CONNECTED }
    private var state = ConnectionState.IDLE

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                startFreenetService()
            } else {
                state = ConnectionState.IDLE
                renderUi()
                Toast.makeText(this, "VPN permission denied", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ringView = findViewById(R.id.connectRingView)
        ringLabel = findViewById(R.id.ringLabel)
        timerText = findViewById(R.id.timerText)
        statusText = findViewById(R.id.statusText)
        countryText = findViewById(R.id.countryText)
        pingText = findViewById(R.id.pingText)
        downloadText = findViewById(R.id.downloadText)
        uploadText = findViewById(R.id.uploadText)
        toggleButton = findViewById(R.id.toggleButton)

        val protocolGroup = findViewById<ChipGroup>(R.id.protocolChipGroup)
        val chipOpenVpn = findViewById<Chip>(R.id.chipOpenVpn)
        val chipWireGuard = findViewById<Chip>(R.id.chipWireGuard)
        val chipIkev2Mask = findViewById<Chip>(R.id.chipIkev2Mask)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)

        profilesCount = ProfileRepository(this).loadProfilesCountSafe()

        val normalBg = ContextCompat.getColorStateList(this, R.color.surface_card)
        val normalStroke = ContextCompat.getColor(this, R.color.border_subtle)
        val normalText = ContextCompat.getColor(this, R.color.text_primary)
        val activeText = ContextCompat.getColor(this, R.color.bg_dark)

        fun styleChips(checkedId: Int) {
            val map = listOf(
                chipOpenVpn to R.color.accent_cyan,
                chipWireGuard to R.color.accent_green,
                chipIkev2Mask to R.color.accent_amber
            )
            for ((chip, activeColorRes) in map) {
                val isSelected = chip.id == checkedId
                val activeColor = ContextCompat.getColor(this, activeColorRes)
                chip.chipBackgroundColor = if (isSelected) ColorStateList.valueOf(activeColor) else normalBg
                chip.chipStrokeColor = ColorStateList.valueOf(if (isSelected) activeColor else normalStroke)
                chip.setTextColor(if (isSelected) activeText else normalText)
            }
        }

        protocolGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull() ?: R.id.chipOpenVpn
            selectedProtocol = when (checkedId) {
                R.id.chipWireGuard -> "WireGuard"
                R.id.chipIkev2Mask -> "IKEv2 Mask"
                else -> "OpenVPN"
            }
            styleChips(checkedId)
            if (state == ConnectionState.IDLE) {
                statusText.text = "Profiles: $profilesCount • $selectedProtocol"
            }
        }
        styleChips(protocolGroup.checkedChipId.takeIf { it != -1 } ?: R.id.chipOpenVpn)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> true
                R.id.nav_profiles -> {
                    Toast.makeText(this, "Profiles loaded: $profilesCount", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    false
                }
                else -> false
            }
        }

        renderUi()

        toggleButton.setOnClickListener {
            when (state) {
                ConnectionState.IDLE -> requestVpnAndStart()
                ConnectionState.CONNECTING, ConnectionState.CONNECTED -> stopFreenetService()
            }
        }
    }

    private fun requestVpnAndStart() {
        val prepareIntent = VpnService.prepare(this)
        state = ConnectionState.CONNECTING
        renderUi()
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startFreenetService()
        }
    }

    private fun startFreenetService() {
        val intent = Intent(this, FreenetVpnService::class.java).apply {
            action = FreenetVpnService.ACTION_START
            putExtra("protocol", selectedProtocol)
        }
        ContextCompat.startForegroundService(this, intent)
        state = ConnectionState.CONNECTED
        renderUi()
    }

    private fun stopFreenetService() {
        val intent = Intent(this, FreenetVpnService::class.java).apply {
            action = FreenetVpnService.ACTION_STOP
        }
        startService(intent)
        state = ConnectionState.IDLE
        renderUi()
    }

    private fun stopTimer() {
        tickerRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable = null
    }

    private fun startTimer() {
        stopTimer()
        connectedSinceElapsed = SystemClock.elapsedRealtime()
        val task = object : Runnable {
            override fun run() {
                if (state != ConnectionState.CONNECTED) return
                val sec = ((SystemClock.elapsedRealtime() - connectedSinceElapsed) / 1000L).coerceAtLeast(0L)
                timerText.text = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
                downloadText.text = String.format(Locale.US, "%.1f MB/s", 1.4 + ((sec % 7) * 0.35))
                uploadText.text = String.format(Locale.US, "%.1f MB/s", 0.4 + ((sec % 5) * 0.18))
                handler.postDelayed(this, 1000L)
            }
        }
        tickerRunnable = task
        handler.post(task)
    }

    private fun renderUi() {
        when (state) {
            ConnectionState.IDLE -> {
                stopTimer()
                ringView.setIdleBlue()
                ringLabel.text = "READY"
                ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_cyan))
                timerText.text = "00:00:00"
                statusText.text = "Profiles: $profilesCount • $selectedProtocol"
                countryText.text = "Location: --"
                pingText.text = "-- ms"
                downloadText.text = "0.0 MB/s"
                uploadText.text = "0.0 MB/s"
                toggleButton.text = "Connect"
                toggleButton.backgroundTintList = ContextCompat.getColorStateList(this, R.color.accent_cyan)
            }
            ConnectionState.CONNECTING -> {
                stopTimer()
                ringView.startConnectingAnimation(timeoutMillis = 30_000L)
                ringLabel.text = "CONNECTING"
                ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
                statusText.text = "Dialing $selectedProtocol..."
                countryText.text = "Location: Resolving..."
                pingText.text = "Testing..."
                toggleButton.text = "Cancel"
                toggleButton.backgroundTintList = ContextCompat.getColorStateList(this, R.color.accent_amber)
            }
            ConnectionState.CONNECTED -> {
                ringView.setConnectedGreen()
                ringLabel.text = "CONNECTED"
                ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
                statusText.text = "Protected • $selectedProtocol"
                countryText.text = "Location: Germany (DE) • Edge"
                pingText.text = "64 ms"
                toggleButton.text = "Disconnect"
                toggleButton.backgroundTintList = ContextCompat.getColorStateList(this, R.color.surface_elevated)
                startTimer()
            }
        }
    }

    override fun onDestroy() {
        stopTimer()
        super.onDestroy()
    }
}
