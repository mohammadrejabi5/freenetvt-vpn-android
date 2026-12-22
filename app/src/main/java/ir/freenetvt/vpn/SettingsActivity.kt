package ir.freenetvt.vpn

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<MaterialSwitch>(R.id.switchKillSwitch)?.setOnCheckedChangeListener { _, checked ->
            toast("Kill Switch: ${if (checked) "ON" else "OFF"}")
        }
        findViewById<MaterialSwitch>(R.id.switchAutoReconnect)?.setOnCheckedChangeListener { _, checked ->
            toast("Auto Reconnect: ${if (checked) "ON" else "OFF"}")
        }
        findViewById<MaterialSwitch>(R.id.switchSplitTunnel)?.setOnCheckedChangeListener { _, checked ->
            toast("Split Tunneling: ${if (checked) "ON" else "OFF"}")
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
