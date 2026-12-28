package id.elvano.billing.core.network

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object HmacAuthHelper {
    private val secureRandom = SecureRandom()
    private const val ALGORITHM = "HmacSHA256"
    @Synchronized fun createNonce(): String = randomHex(16)
    @Synchronized fun createSecret(): String = randomHex(32)
    @Synchronized fun generateDeviceSecret(): String = createSecret()
    fun sign(secretHex: String, nonce: String, unitId: String, clientId: String, clientEpochMs: Long): String {
        require(nonce.isNotBlank() && unitId.isNotBlank() && clientId.isNotBlank())
        val key = decodeHex(secretHex) ?: throw IllegalArgumentException("deviceSecret harus hex valid")
        require(key.size == 32)
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(key, ALGORITHM))
        return mac.doFinal("$nonce|$unitId|$clientId|$clientEpochMs".toByteArray(Charsets.UTF_8)).toHex()
    }
    fun verify(secretHex: String, nonce: String, unitId: String, clientId: String, clientEpochMs: Long, signatureHex: String): Boolean {
        val supplied = decodeHex(signatureHex) ?: return false
        if (supplied.size != 32) return false
        return runCatching { MessageDigest.isEqual(sign(secretHex, nonce, unitId, clientId, clientEpochMs).decodeHexStrict(), supplied) }.getOrDefault(false)
    }
    @Deprecated("Use unit-bound HMAC")
    fun sign(secret: String, nonce: String): String {
        val mac = Mac.getInstance(ALGORITHM); mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), ALGORITHM))
        return mac.doFinal(nonce.toByteArray(Charsets.UTF_8)).toHex()
    }
    @Deprecated("Use unit-bound HMAC")
    fun verify(secret: String, nonce: String, responseHex: String): Boolean {
        val supplied = decodeHex(responseHex) ?: return false
        return runCatching { MessageDigest.isEqual(sign(secret, nonce).decodeHexStrict(), supplied) }.getOrDefault(false)
    }
    private fun randomHex(size: Int) = ByteArray(size).also(secureRandom::nextBytes).toHex()
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun decodeHex(value: String): ByteArray? {
        if (value.isEmpty() || value.length % 2 != 0 || value.any { it.digitToIntOrNull(16) == null }) return null
        return ByteArray(value.length / 2) { value.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
    private fun String.decodeHexStrict() = requireNotNull(decodeHex(this))
}
