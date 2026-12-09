package de.sudokufriends.android.util

import java.net.Inet4Address
import java.net.NetworkInterface

/** LAN-IP des Geräts, die anderen Geräten im selben WLAN erreichbar ist. */
fun localIpAddress(): String? = try {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress
} catch (_: Exception) {
    null
}
