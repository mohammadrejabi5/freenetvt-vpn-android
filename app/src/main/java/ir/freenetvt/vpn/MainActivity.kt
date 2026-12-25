package ir.freenetvt.vpn

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var connectRunnable: Runnable? = null
    private var tickerRunnable: Runnable? = null
    private var connectedSinceElapsed = 0L
    private var selectedProtocol = "OpenVPN"

    private enum class ConnectionState { IDLE, CONNECTING, CONNECTED }
    private var state = ConnectionState.IDLE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val ringView = findViewById<ConnectRingView>(R.id.connectRingView)
        val ringLabel = findViewById<TextView>(R.id.ringLabel)
        val timerText = findViewById<TextView>(R.id.timerText)
        val statusText = findViewById<TextView>(R.id.statusText)
        val countryText = findViewById<TextView>(R.id.countryText)
        val pingText = findViewById<TextView>(R.id.pingText)
        val downloadText = findViewById<TextView>(R.id.downloadText)
        val uploadText = findViewById<TextView>(R.id.uploadText)
        val toggleButton = findViewById<MaterialButton>(R.id.toggleButton)
        val protocolGroup = findViewById<ChipGroup>(R.id.protocolChipGroup)
        val chipOpenVpn = findViewById<Chip>(R.id.chipOpenVpn)
        val chipWireGuard = findViewById<Chip>(R.id.chipWireGuard)
        val chipIkev2Mask = findViewById<Chip>(R.id.chipIkev2Mask)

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
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)

        val count = ProfileRepository(this).loadProfilesCountSafe()

        fun stopTimer() {
            tickerRunnable?.let { handler.removeCallbacks(it) }
            tickerRunnable = null
        }

        fun startTimer() {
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

        fun renderUi() {
            when (state) {
                ConnectionState.IDLE -> {
                    stopTimer()
                    ringView.setIdleBlue()
                    ringLabel.text = "READY"
                    ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_cyan))
                    timerText.text = "00:00:00"
                    statusText.text = "Profiles: $count • $selectedProtocol"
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

        protocolGroup.setOnCheckedStateChangeListener { _, checkedIds ->
                val checkedId = checkedIds.firstOrNull() ?: R.id.chipOpenVpn
                selectedProtocol = when (checkedId) {
                    R.id.chipWireGuard -> "WireGuard"
                    R.id.chipIkev2Mask -> "IKEv2 Mask"
                    else -> "OpenVPN"
                }
                styleChips(checkedId)
                if (state == ConnectionState.IDLE) statusText.text = "Profiles: $count • $selectedProtocol"
            }
            styleChips(protocolGroup.checkedChipId.takeIf { it != -1 } ?: R.id.chipOpenVpn)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> true
                R.id.nav_profiles -> { Toast.makeText(this, "Profiles loaded: $count", Toast.LENGTH_SHORT).show(); true }
                R.id.nav_settings -> { startActivity(Intent(this, SettingsActivity::class.java)); false }
                else -> false
            }
        }

        renderUi()

        toggleButton.setOnClickListener {
            connectRunnable?.let { handler.removeCallbacks(it) }
            when (state) {
                ConnectionState.IDLE -> {
                    state = ConnectionState.CONNECTING
                    renderUi()
                    val finishAction = Runnable {
                        if (state == ConnectionState.CONNECTING) { state = ConnectionState.CONNECTED; renderUi() }
                    }
                    connectRunnable = finishAction
                    handler.postDelayed(finishAction, 1500L)
                }
                ConnectionState.CONNECTING, ConnectionState.CONNECTED -> { state = ConnectionState.IDLE; renderUi() }
            }
        }
    }

    override fun onDestroy() {
        connectRunnable?.let { handler.removeCallbacks(it) }
        tickerRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }
}
