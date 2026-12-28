package id.elvano.billing.tv.hdmi

interface HdmiInputController {
    fun getAvailableHdmiInputs(): List<HdmiInputOption>
    fun switchToInput(inputId: String, fallbackLiveTvPackage: String?): HdmiSwitchResult
}
