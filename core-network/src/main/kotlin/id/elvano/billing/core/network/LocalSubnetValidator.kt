package id.elvano.billing.core.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

object LocalSubnetValidator {
    fun isAllowed(address: InetAddress): Boolean {
        val bytes = address.address
        if (address is Inet6Address && bytes.size == 16 && bytes.take(10).all { it == 0.toByte() } &&
            bytes[10] == 0xff.toByte() && bytes[11] == 0xff.toByte()
        ) {
            return isAllowed(InetAddress.getByAddress(bytes.copyOfRange(12, 16)))
        }
        if (address.isMulticastAddress || address.isAnyLocalAddress) return false
        if (address.isLoopbackAddress) return address.hostAddress == "127.0.0.1" || address.hostAddress == "::1" || address is Inet4Address
        return when (address) {
            is Inet4Address -> {
                val b = bytes.map { it.toInt() and 0xff }
                b[0] == 10 || (b[0] == 172 && b[1] in 16..31) || (b[0] == 192 && b[1] == 168)
            }
            is Inet6Address -> bytes.contentEquals(ByteArray(16).also { it[15] = 1 }) ||
                ((bytes[0].toInt() and 0xfe) == 0xfc)
            else -> false
        }
    }

    fun isAllowed(hostAddress: String): Boolean {
        val value = hostAddress.trim().removePrefix("[").removeSuffix("]")
        if (value.isEmpty() || value.any { it.isLetter() && it !in "abcdefABCDEF" } ||
            value.any { it !in "0123456789abcdefABCDEF:." }
        ) return false
        return runCatching { isAllowed(InetAddress.getByName(value)) }.getOrDefault(false)
    }
}
