package ir.freenetvt.vpn

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.Executors

class ProfilesActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("freenetvt_prefs", MODE_PRIVATE) }
    private val repo by lazy { ProfileRepository(this) }
    private val executor = Executors.newCachedThreadPool()

    private var protocolKey = "openvpn"
    private var profiles: List<ProfileRepository.ServerProfile> = emptyList()
    private val pingResults = mutableMapOf<String, Long?>()

    private lateinit var titleText: TextView
    private lateinit var statusText: TextView
    private lateinit var listView: ListView
    private lateinit var switchAuto: MaterialSwitch
    private lateinit var bottomNav: BottomNavigationView

    private val indexUrl =
        "https://raw.githubusercontent.com/mohammadrejabi5/freenetvt-vpn-android/main/configs/dist/index.json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profiles)

        protocolKey = intent.getStringExtra("protocol") ?: "all"
            ?: prefs.getString("selected_protocol", "openvpn")
            ?: "openvpn"

        titleText = findViewById(R.id.profilesTitle)
        statusText = findViewById(R.id.profilesStatus)
        listView = findViewById(R.id.profilesListView)
        switchAuto = findViewById(R.id.switchAutoSelect)
        bottomNav = findViewById(R.id.bottomNav)

        titleText.text = "Profiles • ${protocolKey.uppercase()}"

        val autoMode = prefs.getBoolean("auto_mode_$protocolKey", true)
        switchAuto.isChecked = autoMode
        switchAuto.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_mode_$protocolKey", checked).apply()
            updateStatusText()
        }

        findViewById<MaterialButton>(R.id.btnSyncConfigs).setOnClickListener {
            syncIndexFromGitHub()
        }

        findViewById<MaterialButton>(R.id.btnPingAll).setOnClickListener {
            pingAllServers()
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            val item = profiles.getOrNull(position) ?: return@setOnItemClickListener
            val ping = pingResults[item.id]
            if (!switchAuto.isChecked && ping == null) {
                Toast.makeText(this, "Ping this server first", Toast.LENGTH_SHORT).show()
                return@setOnItemClickListener
            }
            prefs.edit()
                .putBoolean("auto_mode_$protocolKey", false)
                .putString("active_profile_id_$protocolKey", item.id)
                .apply()
            switchAuto.isChecked = false
            Toast.makeText(this, "Selected: ${item.name}", Toast.LENGTH_SHORT).show()
            updateStatusText()
        }

        bottomNav.selectedItemId = R.id.nav_profiles
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_profiles -> true
                R.id.nav_home -> {
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                    finish()
                    true
                }
                R.id.nav_settings -> {
                    startActivity(
                        Intent(this, SettingsActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                    finish()
                    true
                }
                else -> false
            }
        }

        loadProfilesAndRender()
    }

    override fun onResume() {
        super.onResume()
        bottomNav.selectedItemId = R.id.nav_profiles
    }

    private fun loadProfilesAndRender() {
        profiles = repo.loadServerProfiles(protocolKey)
        val activeId = prefs.getString("active_profile_id_$protocolKey", null)
        val rows = profiles.map { p ->
            val pingText = pingResults[p.id]?.let { "${it}ms" } ?: "untested"
            val mark = if (p.id == activeId) "✓ " else ""
            val hostInfo = if (p.host != null && p.port != null) "${p.host}:${p.port}" else "config"
            "$mark${p.name} • $hostInfo • $pingText"
        }
        listView.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, rows)
        updateStatusText()
    }

    private fun syncIndexFromGitHub() {
        statusText.text = "Syncing index.json..."
        executor.execute {
            val fetched = runCatching {
                URL(indexUrl).openStream().bufferedReader().use { it.readText() }
            }.getOrNull()

            runOnUiThread {
                if (!fetched.isNullOrBlank()) {
                    repo.saveCachedIndexJson(fetched)
                    pingResults.clear()
                    loadProfilesAndRender()
                    Toast.makeText(this, "Synced from GitHub", Toast.LENGTH_SHORT).show()
                } else {
                    statusText.text = "Sync failed • Using cached/sample profiles"
                    Toast.makeText(this, "Sync failed", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun pingAllServers() {
        if (profiles.isEmpty()) {
            Toast.makeText(this, "No profiles to ping", Toast.LENGTH_SHORT).show()
            return
        }
        statusText.text = "Pinging ${profiles.size} servers..."
        executor.execute {
            for (p in profiles) {
                val host = p.host
                val port = p.port
                pingResults[p.id] = if (host != null && port != null) {
                    measureTcpPingMs(host, port, timeoutMs = 1500)
                } else {
                    null
                }
            }

            val best = profiles
                .mapNotNull { p -> pingResults[p.id]?.let { ms -> p to ms } }
                .minByOrNull { it.second }
                ?.first

            runOnUiThread {
                if (switchAuto.isChecked && best != null) {
                    prefs.edit().putString("active_profile_id_$protocolKey", best.id).apply()
                    Toast.makeText(this, "Auto selected: ${best.name}", Toast.LENGTH_SHORT).show()
                }
                loadProfilesAndRender()
            }
        }
    }

    private fun measureTcpPingMs(host: String, port: Int, timeoutMs: Int): Long? {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        }.getOrNull()
    }

    private fun updateStatusText() {
        val activeId = prefs.getString("active_profile_id_$protocolKey", null) ?: "NONE"
        val modeLabel = if (switchAuto.isChecked) "AUTO" else "MANUAL"
        statusText.text = "Mode: $modeLabel • Active: $activeId • Count: ${profiles.size}"
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
