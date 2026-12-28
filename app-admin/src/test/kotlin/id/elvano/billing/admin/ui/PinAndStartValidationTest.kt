package id.elvano.billing.admin.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinAndStartValidationTest {
    @Test fun pinMustBeFourToSixDigitsAndMatch() {
        assertTrue(AdminInputValidation.validPin("1234"))
        assertTrue(AdminInputValidation.validPin("123456"))
        assertFalse(AdminInputValidation.validPin("123"))
        assertFalse(AdminInputValidation.validPin("12a4"))
        assertFalse(AdminInputValidation.validPinConfirmation("1234", "4321"))
    }
    @Test fun openBillingDefaultAndHardLimitAreBounded() {
        assertEquals(360, AdminInputValidation.openBillingLimit(360))
        assertEquals(720, AdminInputValidation.openBillingLimit(720))
        assertNull(AdminInputValidation.openBillingLimit(721))
        assertNull(AdminInputValidation.openBillingLimit(24 * 60))
    }
    @Test fun extendReduceAndZeroRemainderValidation() {
        assertEquals(2_700_000L, AdminInputValidation.adjustRemaining(1_800_000L, 15, true))
        assertEquals(900_000L, AdminInputValidation.adjustRemaining(1_800_000L, 15, false))
        assertNull(AdminInputValidation.adjustRemaining(900_000L, 15, false))
    }
}
