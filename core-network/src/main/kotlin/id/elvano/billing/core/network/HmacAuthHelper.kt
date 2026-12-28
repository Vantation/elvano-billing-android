package id.elvano.billing.core.network

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object HmacAuthHelper {
    private const val ALGORITHM = "HmacSHA256"

    fun createNonce(byteCount: Int = 32): String {
        require(byteCount in 16..64)
        val bytes = ByteArray(byteCount)
        java.security.SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sign(secret: String, nonce: String): String {
        require(secret.isNotBlank())
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), ALGORITHM))
        return mac.doFinal(nonce.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun verify(secret: String, nonce: String, responseHex: String): Boolean {
        if (responseHex.length != 64) return false
        return runCatching {
            MessageDigest.isEqual(
                sign(secret, nonce).toByteArray(StandardCharsets.US_ASCII),
                responseHex.lowercase().toByteArray(StandardCharsets.US_ASCII)
            )
        }.getOrDefault(false)
    }
}
