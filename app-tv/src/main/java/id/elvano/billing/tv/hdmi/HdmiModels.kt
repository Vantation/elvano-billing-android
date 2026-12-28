package id.elvano.billing.tv.hdmi

data class HdmiInputOption(
    val inputId: String,
    val label: String,
    val customLabel: String?,
    val isConnected: Boolean,
    val isPassthrough: Boolean
)

sealed interface HdmiSwitchResult {
    data class Success(val tier: String, val target: String) : HdmiSwitchResult
    data class Skipped(val reason: String) : HdmiSwitchResult
    data class ManualRequired(val reason: String, val detail: String) : HdmiSwitchResult
}
