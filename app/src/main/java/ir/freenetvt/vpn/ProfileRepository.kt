package ir.freenetvt.vpn

import android.content.Context
import org.json.JSONObject

data class VpnProfile(
    val id: String,
    val name: String,
    val protocol: String,
    val endpoint: String,
    val port: Int,
    val mtu: Int,
    val healthy: Boolean
)

class ProfileRepository(private val context: Context) {

    fun loadSampleProfiles(assetFileName: String = "profiles.sample.json"): List<VpnProfile> {
        val rawJson = context.assets.open(assetFileName).bufferedReader().use { it.readText() }
        val root = JSONObject(rawJson)
        val array = root.optJSONArray("profiles") ?: return emptyList()

        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(
                    VpnProfile(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        protocol = item.optString("protocol"),
                        endpoint = item.optString("endpoint"),
                        port = item.optInt("port", 51820),
                        mtu = item.optInt("mtu", 1280),
                        healthy = item.optBoolean("healthy", true)
                    )
                )
            }
        }
    }
}
