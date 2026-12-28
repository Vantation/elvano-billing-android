package id.elvano.billing.tv.hdmi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HdmiSwitchCoordinatorTest {
    private class Fake(var result: HdmiSwitchResult) : HdmiInputController {
        var calls = 0
        override fun getAvailableHdmiInputs() = emptyList<HdmiInputOption>()
        override fun switchToInput(inputId: String, fallbackLiveTvPackage: String?): HdmiSwitchResult {
            calls++
            return result
        }
    }

    @Test fun disabledAndMissingSelectionDoNotSwitch() {
        val fake = Fake(HdmiSwitchResult.Success("TIER_1_TIF", "input"))
        val coordinator = HdmiSwitchCoordinator(fake)
        assertEquals(HdmiSwitchResult.Skipped("DISABLED"), coordinator.onStartSessionEvent("S-01", false, "input", null))
        assertEquals(HdmiSwitchResult.Skipped("NOT_CONFIGURED"), coordinator.onStartSessionEvent("S-01", true, null, null))
        assertEquals(0, fake.calls)
    }

    @Test fun sessionIsSwitchedOnlyOnceUntilIdle() {
        val fake = Fake(HdmiSwitchResult.Success("TIER_1_TIF", "input"))
        val coordinator = HdmiSwitchCoordinator(fake)
        coordinator.onStartSessionEvent("S-01", true, "input", null)
        assertEquals(HdmiSwitchResult.Skipped("ALREADY_SWITCHED"), coordinator.onStartSessionEvent("S-01", true, "input", null))
        assertEquals(1, fake.calls)
        coordinator.onSessionReturnedToIdle()
        coordinator.onStartSessionEvent("S-02", true, "input", null)
        assertEquals(2, fake.calls)
    }

    @Test fun testSwitchDoesNotConsumeSessionGuard() {
        val fake = Fake(HdmiSwitchResult.Success("TIER_1_TIF", "input"))
        val coordinator = HdmiSwitchCoordinator(fake)
        coordinator.testSwitchNow("input", null)
        coordinator.onStartSessionEvent("S-01", true, "input", null)
        assertEquals(2, fake.calls)
    }

    @Test fun fallbackSuccessAndManualFailureAreRepresented() {
        val fake = Fake(HdmiSwitchResult.Success("TIER_2_LIVE_TV", "vendor.package"))
        val coordinator = HdmiSwitchCoordinator(fake)
        assertEquals(HdmiSwitchResult.Success("TIER_2_LIVE_TV", "vendor.package"), coordinator.testSwitchNow("input", "vendor.package"))
        fake.result = HdmiSwitchResult.ManualRequired("UNSUPPORTED_FIRMWARE", "Gunakan remote")
        assertTrue(coordinator.testSwitchNow("input", null) is HdmiSwitchResult.ManualRequired)
    }
}
