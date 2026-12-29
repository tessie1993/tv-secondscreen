package com.samsungsecondscreen.net

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    /**
     * Returns the phone's best local Wi-Fi IPv4 address for Samsung TV /24 subnet discovery.
     */
    fun getLocalWifiIpAddress(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                val name = ni.name.lowercase()
                val priority = when {
                    name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("ap") -> 100
                    name.startsWith("eth") || name.startsWith("en") -> 80
                    name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("rmnet") -> 10
                    else -> 50
                }
                for (addr in ni.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        candidates.add(priority to host)
                    }
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second
    }
}
