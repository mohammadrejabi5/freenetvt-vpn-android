package ir.freenetvt.vpn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ProfileRepository(private val context: Context) {

    enum class ProtocolType(val key: String) {
        MASQUE("masque"),
        IKEV2("ikev2"),
        WIREGUARD("wireguard"),
        WARP("warp"),
        OPENVPN("openvpn");

        companion object {
            fun fromKey(key: String): ProtocolType = when (key.lowercase()) {
                "wireguard", "wg" -> WIREGUARD
                "ikev2", "ikev2_mask", "ikev2 mask" -> IKEV2
                "masque" -> MASQUE
                "warp" -> WARP
                else -> OPENVPN
            }
        }
    }

    data class ServerProfile(
        val id: String,
        val name: String,
        val protocol: String,
        val host: String? = null,
        val port: Int? = null,
        val url: String? = null,
        val username: String? = null,
        val password: String? = null
    )

    private val cacheFile: File
        get() = File(context.cacheDir, "remote_configs_index.json")

    fun saveCachedIndexJson(jsonText: String) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText(jsonText, Charsets.UTF_8)
        }
    }

    fun loadRawIndexJson(): String {
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            return runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault("")
        }
        return runCatching {
            context.assets.open("profiles.sample.json").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    fun loadProfilesCountSafe(): Int {
        return try {
            loadAllProfiles().size
        } catch (_: Exception) {
            0
        }
    }

    fun loadAllProfiles(): List<String> {
        return ProtocolType.entries.flatMap { profilesByProtocol(it) }
    }

    fun profilesByProtocol(type: ProtocolType): List<String> {
        return loadServerProfiles(type.key).map { it.name }
    }

    fun loadServerProfiles(protocolKey: String): List<ServerProfile> {
        val raw = loadRawIndexJson().trim()
        if (raw.isEmpty()) return emptyList()

        return runCatching {
            val root = JSONObject(raw)
            val protocolsObj = root.optJSONObject("protocols") ?: return emptyList()
            val arr = protocolsObj.optJSONArray(protocolKey.lowercase()) ?: JSONArray()
            val result = mutableListOf<ServerProfile>()
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is JSONObject -> {
                        val id = item.optString("id", "${protocolKey}_$i")
                        val name = item.optString("name", id)
                        val host = item.optString("host").takeIf { it.isNotBlank() }
                        val port = item.optInt("port", -1).takeIf { it > 0 }
                        val url = item.optString("url").takeIf { it.isNotBlank() }
                        val username = item.optString("username").takeIf { it.isNotBlank() }
                        val password = item.optString("password").takeIf { it.isNotBlank() }
                        result.add(
                            ServerProfile(
                                id = id,
                                name = name,
                                protocol = protocolKey.lowercase(),
                                host = host,
                                port = port,
                                url = url,
                                username = username,
                                password = password
                            )
                        )
                    }
                    is String -> {
                        result.add(
                            ServerProfile(
                                id = "${protocolKey}_$i",
                                name = item,
                                protocol = protocolKey.lowercase()
                            )
                        )
                    }
                }
            }
            result
        }.getOrDefault(emptyList())
    }
}
