package id.elvano.billing.admin.local

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.adminPrefsDataStore by preferencesDataStore(name = "admin_preferences")

class DataStoreAdminPrefsStore(private val context: Context) : AdminPrefsStore {
    private val salt = stringPreferencesKey("pin_salt_hex")
    private val hash = stringPreferencesKey("pin_hash_hex")
    private val attempts = intPreferencesKey("pin_failed_attempts")
    private val lockout = longPreferencesKey("pin_lockout_until_epoch_ms")
    private val clientId = stringPreferencesKey("admin_client_id")
    private val clientName = stringPreferencesKey("admin_client_name")
    private val ps3 = longPreferencesKey("default_hourly_rate_ps3_idr")
    private val ps4 = longPreferencesKey("default_hourly_rate_ps4_idr")
    private val openMax = intPreferencesKey("default_open_billing_max_minutes")
    private val warning = intPreferencesKey("warning_minutes")

    override suspend fun read(): AdminPreferences {
        val p = context.adminPrefsDataStore.data.first()
        return AdminPreferences(
            p[salt] ?: "", p[hash] ?: "", p[attempts] ?: 0, p[lockout] ?: 0L,
            p[clientId] ?: "ADMIN-HP-01", p[clientName] ?: "HP Kasir Utama",
            p[ps3] ?: 5_000L, p[ps4] ?: 8_000L, p[openMax] ?: 360, p[warning] ?: 5
        )
    }

    override suspend fun write(preferences: AdminPreferences) {
        require(preferences.pinSaltHex.isEmpty() || preferences.pinSaltHex.matches(Regex("[0-9a-f]{32}")))
        require(preferences.pinHashHex.isEmpty() || preferences.pinHashHex.matches(Regex("[0-9a-f]{64}")))
        context.adminPrefsDataStore.edit {
            it[salt] = preferences.pinSaltHex
            it[hash] = preferences.pinHashHex
            it[attempts] = preferences.pinFailedAttempts.coerceAtLeast(0)
            it[lockout] = preferences.pinLockoutUntilEpochMs.coerceAtLeast(0L)
            it[clientId] = preferences.adminClientId
            it[clientName] = preferences.adminClientName
            it[ps3] = preferences.defaultHourlyRatePs3Idr
            it[ps4] = preferences.defaultHourlyRatePs4Idr
            it[openMax] = preferences.defaultOpenBillingMaxMinutes
            it[warning] = preferences.warningMinutes
        }
    }
}
