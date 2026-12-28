package id.elvano.billing.tv.hdmi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HdmiSwitchCoordinator(private val controller: HdmiInputController) {
    private val lock = Any()
    private var lastSwitchedSessionId: String? = null
    private val mutableLastResult = MutableStateFlow<HdmiSwitchResult?>(null)
    val lastResult: StateFlow<HdmiSwitchResult?> = mutableLastResult.asStateFlow()

    fun onStartSessionEvent(
        sessionId: String?,
        autoSwitchEnabled: Boolean,
        selectedInputId: String?,
        fallbackLiveTvPackage: String?
    ): HdmiSwitchResult = synchronized(lock) {
        val result = when {
            !autoSwitchEnabled -> HdmiSwitchResult.Skipped("DISABLED")
            selectedInputId.isNullOrBlank() -> HdmiSwitchResult.Skipped("NOT_CONFIGURED")
            sessionId != null && sessionId == lastSwitchedSessionId -> HdmiSwitchResult.Skipped("ALREADY_SWITCHED")
            else -> controller.switchToInput(selectedInputId, fallbackLiveTvPackage).also {
                if (it is HdmiSwitchResult.Success && sessionId != null) lastSwitchedSessionId = sessionId
            }
        }
        mutableLastResult.value = result
        result
    }

    fun onSessionReturnedToIdle() = synchronized(lock) { lastSwitchedSessionId = null }

    fun testSwitchNow(selectedInputId: String?, fallbackLiveTvPackage: String?): HdmiSwitchResult {
        val result = if (selectedInputId.isNullOrBlank()) HdmiSwitchResult.Skipped("NOT_CONFIGURED")
        else controller.switchToInput(selectedInputId, fallbackLiveTvPackage)
        mutableLastResult.value = result
        return result
    }
}
