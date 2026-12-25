package ir.freenetvt.vpn

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var connectRunnable: Runnable? = null

    private enum class ConnectionState {
        IDLE,
        CONNECTING,
        CONNECTED
    }

    private var state = ConnectionState.IDLE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val ringView = findViewById<ConnectRingView>(R.id.connectRingView)
        val ringLabel = findViewById<TextView>(R.id.ringLabel)
        val statusText = findViewById<TextView>(R.id.statusText)
        val toggleButton = findViewById<MaterialButton>(R.id.toggleButton)

        val repository = ProfileRepository(this)
        val count = repository.loadProfilesCountSafe()

        fun renderUi() {
            when (state) {
                ConnectionState.IDLE -> {
                    ringView.setIdleBlue()
                    ringLabel.text = "READY"
                    ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_cyan))
                    statusText.text = "Profiles: $count"
                    toggleButton.text = "Connect"
                    toggleButton.backgroundTintList =
                        ContextCompat.getColorStateList(this, R.color.accent_cyan)
                }
                ConnectionState.CONNECTING -> {
                    ringView.startConnectingAnimation(timeoutMillis = 30_000L)
                    ringLabel.text = "CONNECTING"
                    ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
                    statusText.text = "Establishing tunnel..."
                    toggleButton.text = "Cancel"
                    toggleButton.backgroundTintList =
                        ContextCompat.getColorStateList(this, R.color.accent_amber)
                }
                ConnectionState.CONNECTED -> {
                    ringView.setConnectedGreen()
                    ringLabel.text = "CONNECTED"
                    ringLabel.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
                    statusText.text = "Protected • Profiles: $count"
                    toggleButton.text = "Disconnect"
                    toggleButton.backgroundTintList =
                        ContextCompat.getColorStateList(this, R.color.surface_elevated)
                }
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
                        if (state == ConnectionState.CONNECTING) {
                            state = ConnectionState.CONNECTED
                            renderUi()
                        }
                    }
                    connectRunnable = finishAction
                    handler.postDelayed(finishAction, 1500L)
                }
                ConnectionState.CONNECTING, ConnectionState.CONNECTED -> {
                    state = ConnectionState.IDLE
                    renderUi()
                }
            }
        }
    }

    override fun onDestroy() {
        connectRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }
}
