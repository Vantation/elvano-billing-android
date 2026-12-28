package id.elvano.billing.tv.config

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import id.elvano.billing.core.network.HmacAuthHelper
import id.elvano.billing.protocol.model.ConsoleType
import kotlinx.coroutines.flow.first

private val Context.tvConfigDataStore by preferencesDataStore(name = "tv_device_config")

data class TvDeviceConfig(
    val unitId: String = "UNIT-01",
    val unitName: String = "PlayStation 1",
    val consoleType: ConsoleType = ConsoleType.PS3,
    val deviceSecret: String,
    val warningAudioEnabled: Boolean = true
)

interface TvConfigStore {
    suspend fun get(): TvDeviceConfig
    suspend fun update(config: TvDeviceConfig)
}

class DataStoreTvConfigStore(private val context: Context) : TvConfigStore {
    private val unitIdKey = stringPreferencesKey("unit_id")
    private val unitNameKey = stringPreferencesKey("unit_name")
    private val consoleKey = stringPreferencesKey("console_type")
    private val secretKey = stringPreferencesKey("device_secret")
    private val warningAudioKey = booleanPreferencesKey("warning_audio_enabled")

    override suspend fun get(): TvDeviceConfig {
        context.tvConfigDataStore.edit { preferences ->
            if (preferences[secretKey].isNullOrBlank()) preferences[secretKey] = HmacAuthHelper.generateDeviceSecret()
        }
        val prefs = context.tvConfigDataStore.data.first()
        val secret = requireNotNull(prefs[secretKey])
        return TvDeviceConfig(
            unitId = prefs[unitIdKey] ?: "UNIT-01",
            unitName = prefs[unitNameKey] ?: "PlayStation 1",
            consoleType = runCatching { ConsoleType.valueOf(prefs[consoleKey] ?: "PS3") }.getOrDefault(ConsoleType.PS3),
            deviceSecret = secret,
            warningAudioEnabled = prefs[warningAudioKey] ?: true
        )
    }

    override suspend fun update(config: TvDeviceConfig) {
        require(config.unitId.matches(Regex("UNIT-0[1-6]")))
        require(config.deviceSecret.matches(Regex("[0-9a-fA-F]{64}")))
        context.tvConfigDataStore.edit {
            it[unitIdKey] = config.unitId
            it[unitNameKey] = config.unitName
            it[consoleKey] = config.consoleType.name
            it[secretKey] = config.deviceSecret
            it[warningAudioKey] = config.warningAudioEnabled
        }
    }
}
