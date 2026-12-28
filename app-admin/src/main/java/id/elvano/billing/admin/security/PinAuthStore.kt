package id.elvano.billing.admin.security

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.pinStore by preferencesDataStore("admin_pin")
class PinAuthStore(private val context: Context) {
    private val saltKey = stringPreferencesKey("salt")
    private val hashKey = stringPreferencesKey("hash")
    private val failuresKey = intPreferencesKey("failures")
    private val blockedKey = longPreferencesKey("blocked_until")
    suspend fun hasPin() = context.pinStore.data.first()[hashKey] != null
    suspend fun setPin(pin: String) {
        require(pin.matches(Regex("\\d{4,6}")))
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        context.pinStore.edit { it[saltKey] = salt.hex(); it[hashKey] = derive(pin, salt).hex(); it[failuresKey] = 0; it[blockedKey] = 0L }
    }
    suspend fun verify(pin: String, now: Long = System.currentTimeMillis()): Result {
        val prefs = context.pinStore.data.first()
        val until = prefs[blockedKey] ?: 0L
        if (now < until) return Result.Blocked((until - now) / 1000L + 1L)
        val salt = prefs[saltKey]?.unhex() ?: return Result.NotConfigured
        val expected = prefs[hashKey]?.unhex() ?: return Result.NotConfigured
        val valid = MessageDigest.isEqual(expected, derive(pin, salt))
        context.pinStore.edit {
            if (valid) { it[failuresKey] = 0; it[blockedKey] = 0L }
            else {
                val failures = (it[failuresKey] ?: 0) + 1
                if (failures >= 5) { it[failuresKey] = 0; it[blockedKey] = now + 60_000L } else it[failuresKey] = failures
            }
        }
        return if (valid) Result.Accepted else Result.Invalid
    }
    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)).encoded
    sealed interface Result {
        data object Accepted : Result
        data object Invalid : Result
        data object NotConfigured : Result
        data class Blocked(val seconds: Long) : Result
    }
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private fun String.unhex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
