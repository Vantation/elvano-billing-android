package id.elvano.billing.tv.config

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import id.elvano.billing.core.network.HmacAuthHelper
import id.elvano.billing.protocol.model.ConsoleType
import kotlinx.coroutines.flow.first

private val Context.tvConfigDataStore by preferencesDataStore(name = "tv_device_config")

enum class HudCorner { TOP_RIGHT, TOP_LEFT, BOTTOM_RIGHT, BOTTOM_LEFT }

data class TvDeviceConfig(
    val unitId: String = "UNIT-01",
    val unitName: String = "PlayStation 1",
    val consoleType: ConsoleType = ConsoleType.PS3,
    val deviceSecret: String,
    val warningAudioEnabled: Boolean = true,
    val hudOverlayEnabled: Boolean = true,
    val hudCorner: HudCorner = HudCorner.TOP_RIGHT,
    val autoSwitchHdmiEnabled: Boolean = false,
    val selectedHdmiInputId: String? = null,
    val selectedHdmiLabel: String? = null,
    val fallbackLiveTvPackage: String? = null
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
    private val hudEnabledKey = booleanPreferencesKey("hud_overlay_enabled")
    private val hudCornerKey = stringPreferencesKey("hud_corner")
    private val autoSwitchKey = booleanPreferencesKey("auto_switch_hdmi_enabled")
    private val hdmiInputIdKey = stringPreferencesKey("selected_hdmi_input_id")
    private val hdmiLabelKey = stringPreferencesKey("selected_hdmi_label")
    private val fallbackPackageKey = stringPreferencesKey("fallback_live_tv_package")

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
            warningAudioEnabled = prefs[warningAudioKey] ?: true,
            hudOverlayEnabled = prefs[hudEnabledKey] ?: true,
            hudCorner = runCatching { HudCorner.valueOf(prefs[hudCornerKey] ?: HudCorner.TOP_RIGHT.name) }.getOrDefault(HudCorner.TOP_RIGHT),
            autoSwitchHdmiEnabled = prefs[autoSwitchKey] ?: false,
            selectedHdmiInputId = prefs[hdmiInputIdKey],
            selectedHdmiLabel = prefs[hdmiLabelKey],
            fallbackLiveTvPackage = prefs[fallbackPackageKey]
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
            it[hudEnabledKey] = config.hudOverlayEnabled
            it[hudCornerKey] = config.hudCorner.name
            it[autoSwitchKey] = config.autoSwitchHdmiEnabled
            config.selectedHdmiInputId?.let { value -> it[hdmiInputIdKey] = value } ?: it.remove(hdmiInputIdKey)
            config.selectedHdmiLabel?.let { value -> it[hdmiLabelKey] = value } ?: it.remove(hdmiLabelKey)
            config.fallbackLiveTvPackage?.takeIf(String::isNotBlank)?.let { value -> it[fallbackPackageKey] = value } ?: it.remove(fallbackPackageKey)
        }
    }
}
