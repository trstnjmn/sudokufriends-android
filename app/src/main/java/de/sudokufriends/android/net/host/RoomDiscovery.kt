package de.sudokufriends.android.net.host

import org.json.JSONObject

/** Kleiner UDP-Broadcast, damit Gäste im selben WLAN einen Raumcode auflösen können. */
object RoomDiscovery {
    const val PORT = 8766

    data class Announcement(val code: String, val address: String, val port: Int)

    fun encode(announcement: Announcement): String = JSONObject()
        .put("code", announcement.code)
        .put("address", announcement.address)
        .put("port", announcement.port)
        .toString()

    fun decode(text: String): Announcement? = try {
        val json = JSONObject(text)
        val code = json.optString("code")
        val address = json.optString("address")
        val port = json.optInt("port")
        if (code.length == 6 && address.isNotBlank() && port in 1024..65535) {
            Announcement(code, address, port)
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}
