package com.xiangqi.android.lan

import java.net.Inet4Address
import java.net.NetworkInterface

data class LocalLanInterface(
    val ipAddress: String,
    val broadcastAddress: String?,
    val interfaceName: String
)

object LanNetworkUtils {

    fun findLocalLanInterfaces(): List<LocalLanInterface> {
        val result = ArrayList<LocalLanInterface>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name?.lowercase() ?: ""
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("pdp") ||
                    name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("dummy")
                ) {
                    continue
                }
                for (ifAddr in iface.interfaceAddresses) {
                    val addr = ifAddr.address
                    if (addr !is Inet4Address || addr.isLoopbackAddress) continue
                    val ip = addr.hostAddress ?: continue
                    if (!isPrivateIpv4(ip)) continue
                    val bcast = ifAddr.broadcast?.hostAddress
                    result.add(
                        LocalLanInterface(
                            ipAddress = ip,
                            broadcastAddress = bcast,
                            interfaceName = iface.name ?: ""
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            return emptyList()
        }

        return result.sortedWith(
            compareBy<LocalLanInterface> { interfacePriority(it.interfaceName) }
                .thenBy { it.ipAddress }
        ).distinctBy { it.ipAddress }
    }

    fun isPrivateIpv4(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it !in 0..255 }) return false
        val (a, b) = nums[0] to nums[1]
        return a == 10 ||
            (a == 192 && b == 168) ||
            (a == 172 && b in 16..31)
    }

    fun isValidIpv4(ip: String): Boolean {
        val trimmed = ip.trim()
        val parts = trimmed.split('.')
        if (parts.size != 4) return false
        return parts.all {
            val n = it.toIntOrNull()
            n != null && n in 0..255
        }
    }

    /**
     * Infers the likely hotspot host gateway (e.g. 192.168.43.128 -> 192.168.43.1).
     * Returns null if [localIp] is not private IPv4 or already ends with ".1".
     */
    fun inferGatewayIp(localIp: String): String? {
        val trimmed = localIp.trim()
        if (!isPrivateIpv4(trimmed)) return null
        val parts = trimmed.split('.')
        if (parts.size != 4 || parts[3] == "1") return null
        return "${parts[0]}.${parts[1]}.${parts[2]}.1"
    }

    private fun interfacePriority(name: String): Int {
        val lower = name.lowercase()
        return when {
            lower.startsWith("ap") || lower.startsWith("softap") || lower.startsWith("swlan") -> 0
            lower.startsWith("wlan") || lower.startsWith("wifi") -> 1
            lower.startsWith("eth") -> 2
            lower.startsWith("en") -> 3
            else -> 4
        }
    }
}
