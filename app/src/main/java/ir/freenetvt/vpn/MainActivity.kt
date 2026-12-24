package ir.freenetvt.vpn

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import ir.freenetvt.vpn.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var isConnected = false
    private var selectedProtocol = "OpenVPN"
    private var elapsedSeconds = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val timerRunnable = object : Runnable {
        override fun run() {
            if (!isConnected) return
            elapsedSeconds++
            val h = elapsedSeconds / 3600
            val m = (elapsedSeconds % 3600) / 60
            val s = elapsedSeconds % 60
            binding.tvTimer.text = String.format("%02d:%02d:%02d", h, m, s)
            handler.postDelayed(this, 1000)
        }
    }

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                launchFreenetVpnService()
            } else {
                setUiStateDisconnected(reason = "مجوز VPN داده نشد")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupProtocolChips()
        setupActions()
        renderDisconnectedState()
    }

    private fun setupProtocolChips() {
        binding.chipGroupProtocols.setOnCheckedStateChangeListener { _: ChipGroup, checkedIds ->
            selectedProtocol = when (checkedIds.firstOrNull()) {
                R.id.chipIkev2 -> "IKEv2"
                R.id.chipMasque -> "Masque"
                R.id.chipWireGuard -> "WireGuard"
                else -> "OpenVPN"
            }
            if (!isConnected) {
                binding.tvStatus.text = "Auto Ping Ready • $selectedProtocol"
            }
        }
    }

    private fun setupActions() {
        binding.btnSettings.setOnClickListener {
            runCatching {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        }

        binding.btnConnect.setOnClickListener {
            if (isConnected) {
                disconnect()
            } else {
                onConnectButtonClicked()
            }
        }
    }

    fun onConnectButtonClicked() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            setUiStateConnecting()
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            launchFreenetVpnService()
        }
    }

    private fun launchFreenetVpnService() {
        setUiStateConnecting()
        val intent = Intent(this, FreenetVpnService::class.java).apply {
            action = FreenetVpnService.ACTION_START
        }

        try {
            ContextCompat.startForegroundService(this, intent)
            isConnected = true
            elapsedSeconds = 0L

            val btn = binding.btnConnect as MaterialButton
            btn.isEnabled = true
            btn.text = "DISCONNECT"
            btn.strokeColor = ContextCompat.getColorStateList(this, R.color.accent_green)

            binding.tvStatus.text = "Connected • $selectedProtocol"
            binding.tvLocation.text = "VPN Service Active"
            binding.tvPing.text = "Tunnel established"

            handler.removeCallbacks(timerRunnable)
            handler.postDelayed(timerRunnable, 1000)
        } catch (e: Exception) {
            setUiStateDisconnected(reason = "خطای سرویس: ${e.javaClass.simpleName}")
        }
    }

    private fun setUiStateConnecting() {
        val btn = binding.btnConnect as MaterialButton
        btn.isEnabled = false
        btn.text = "CONNECTING"
        binding.tvStatus.text = "Preparing VPN • $selectedProtocol"
        binding.tvLocation.text = "Location: Requesting permission..."
    }

    private fun setUiStateDisconnected(reason: String) {
        isConnected = false
        handler.removeCallbacks(timerRunnable)
        renderDisconnectedState(statusOverride = reason)
    }

    private fun disconnect() {
        isConnected = false
        handler.removeCallbacks(timerRunnable)

        val intent = Intent(this, FreenetVpnService::class.java).apply {
            action = FreenetVpnService.ACTION_STOP
        }
        runCatching { startService(intent) }
        renderDisconnectedState()
    }

    private fun renderDisconnectedState(statusOverride: String? = null) {
        val btn = binding.btnConnect as MaterialButton
        btn.isEnabled = true
        btn.text = "AUTO\nCONNECT"
        btn.strokeColor = ContextCompat.getColorStateList(this, R.color.accent_cyan)

        binding.tvStatus.text = statusOverride ?: "Auto Ping Ready • $selectedProtocol"
        binding.tvLocation.text = "Location: Waiting for auto-connect"
        binding.tvPing.text = "Best node: Auto-scan on connect"
        binding.tvDown.text = "↓ 0 MB/s"
        binding.tvUp.text = "↑ 0 MB/s"
        binding.tvTimer.text = "00:00:00"
    }

    override fun onDestroy() {
        handler.removeCallbacks(timerRunnable)
        super.onDestroy()
    }
}
