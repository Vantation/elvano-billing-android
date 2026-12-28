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
        var prefs = context.tvConfigDataStore.data.first()
        var secret = prefs[secretKey]
        if (secret.isNullOrBlank()) {
            secret = HmacAuthHelper.generateDeviceSecret()
            context.tvConfigDataStore.edit { it[secretKey] = secret }
            prefs = context.tvConfigDataStore.data.first()
        }
        return TvDeviceConfig(
            prefs[unitIdKey] ?: "UNIT-01",
            prefs[unitNameKey] ?: "PlayStation 1",
            runCatching { ConsoleType.valueOf(prefs[consoleKey] ?: "PS3") }.getOrDefault(ConsoleType.PS3),
            secret,
            prefs[warningAudioKey] ?: true
        )
    }

    override suspend fun update(config: TvDeviceConfig) {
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
