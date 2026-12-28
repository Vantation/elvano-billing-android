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

    fun sign(secretHex: String, nonce: String, unitId: String, clientId: String, clientEpochMs: Long): String {
        require(nonce.isNotBlank() && unitId.isNotBlank() && clientId.isNotBlank())
        val key = decodeHex(secretHex) ?: throw IllegalArgumentException("deviceSecret harus hex valid")
        require(key.size == 32) { "deviceSecret harus 32 byte" }
        val payload = "$nonce|$unitId|$clientId|$clientEpochMs".toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(key, ALGORITHM))
        return mac.doFinal(payload).toHex()
    }

    fun verify(secretHex: String, nonce: String, unitId: String, clientId: String, clientEpochMs: Long, signatureHex: String): Boolean {
        val supplied = decodeHex(signatureHex) ?: return false
        if (supplied.size != 32) return false
        return runCatching { MessageDigest.isEqual(sign(secretHex, nonce, unitId, clientId, clientEpochMs).decodeHexStrict(), supplied) }.getOrDefault(false)
    }

    @Deprecated("Use the unit-bound HMAC overload")
    fun sign(secret: String, nonce: String): String = hmac(secret.toByteArray(Charsets.UTF_8), nonce)

    @Deprecated("Use the unit-bound HMAC overload")
    fun verify(secret: String, nonce: String, responseHex: String): Boolean {
        val expected = runCatching { sign(secret, nonce) }.getOrNull() ?: return false
        val supplied = decodeHex(responseHex) ?: return false
        return MessageDigest.isEqual(expected.decodeHexStrict(), supplied)
    }

    private fun hmac(key: ByteArray, value: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(key, ALGORITHM))
        return mac.doFinal(value.toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun randomHex(size: Int): String = ByteArray(size).also(secureRandom::nextBytes).toHex()
    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private fun decodeHex(value: String): ByteArray? {
        if (value.length % 2 != 0 || value.isEmpty() || value.any { it.digitToIntOrNull(16) == null }) return null
        return ByteArray(value.length / 2) { index -> value.substring(index * 2, index * 2 + 2).toInt(16).toByte() }
    }
    private fun String.decodeHexStrict(): ByteArray = requireNotNull(decodeHex(this))
}
