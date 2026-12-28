package id.elvano.billing.core.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

object LocalSubnetValidator {
    fun isAllowed(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isMulticastAddress) return false
        return when (address) {
            is Inet4Address -> {
                val b = address.address.map { it.toInt() and 0xff }
                (b[0] == 10) ||
                    (b[0] == 172 && b[1] in 16..31) ||
                    (b[0] == 192 && b[1] == 168) ||
                    (b[0] == 169 && b[1] == 254)
            }
            is Inet6Address -> {
                val b = address.address
                val first = b[0].toInt() and 0xff
                (first and 0xfe) == 0xfc || address.isLinkLocalAddress
            }
            else -> false
        }
    }

    fun isAllowed(hostAddress: String): Boolean =
        runCatching { isAllowed(InetAddress.getByName(hostAddress)) }.getOrDefault(false)
}
