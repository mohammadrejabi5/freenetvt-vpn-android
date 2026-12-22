package ir.freenetvt.vpn

import android.content.Context

class ProfileRepository(private val context: Context) {

    enum class ProtocolType {
        MASQUE,
        IKEV2,
        WIREGUARD,
        WARP,
        OPENVPN
    }

    fun loadProfilesCountSafe(): Int {
        return try {
            loadAllProfiles().size
        } catch (_: Exception) {
            0
        }
    }

    fun loadAllProfiles(): List<String> = emptyList()

    fun profilesByProtocol(type: ProtocolType): List<String> = emptyList()
}
