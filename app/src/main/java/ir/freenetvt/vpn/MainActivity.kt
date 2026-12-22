package ir.freenetvt.vpn

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val statusText = findViewById<TextView>(R.id.statusText)
        val toggleButton = findViewById<Button>(R.id.toggleButton)

        val repository = ProfileRepository(this)
        val count = repository.loadProfilesCountSafe()
        statusText.text = "Profiles: $count"

        var connected = false
        toggleButton.setOnClickListener {
            connected = !connected
            toggleButton.text = if (connected) "Disconnect" else "Connect"
            statusText.text = if (connected) "Connected ($count)" else "Ready ($count)"
        }
    }
}
