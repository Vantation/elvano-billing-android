package id.elvano.billing.admin.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinHasher {
    const val DEFAULT_ITERATIONS = 120_000
    const val SALT_BYTES = 16
    const val HASH_BITS = 256
    private val random = SecureRandom()

    data class HashedPin(val saltHex: String, val hashHex: String)

    fun hash(pin: String, iterations: Int = DEFAULT_ITERATIONS): HashedPin {
        require(pin.isNotEmpty())
        require(iterations >= 10_000)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val hash = derive(pin, salt, iterations)
        return HashedPin(salt.toHex(), hash.toHex())
    }

    fun verify(pin: String, saltHex: String, expectedHashHex: String, iterations: Int = DEFAULT_ITERATIONS): Boolean {
        if (iterations < 10_000) return false
        val salt = decodeHex(saltHex) ?: return false
        val expected = decodeHex(expectedHashHex) ?: return false
        if (salt.size != SALT_BYTES || expected.size != HASH_BITS / 8) return false
        val actual = runCatching { derive(pin, salt, iterations) }.getOrNull() ?: return false
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, HASH_BITS)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun decodeHex(value: String): ByteArray? {
        if (value.length % 2 != 0 || value.any { it.digitToIntOrNull(16) == null }) return null
        return ByteArray(value.length / 2) { value.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}
