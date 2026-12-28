package id.elvano.billing.admin.security

import org.junit.Assert.*
import org.junit.Test

class PinHasherTest {
    @Test fun hashAndVerifyUsesLowercaseHexAndNeverPlaintext() {
        val result = PinHasher.hash("4826")
        assertTrue(result.saltHex.matches(Regex("[0-9a-f]{32}")))
        assertTrue(result.hashHex.matches(Regex("[0-9a-f]{64}")))
        assertNotEquals("4826", result.hashHex)
        assertTrue(PinHasher.verify("4826", result.saltHex, result.hashHex))
    }

    @Test fun wrongPinOrSaltFails() {
        val result = PinHasher.hash("4826")
        assertFalse(PinHasher.verify("4827", result.saltHex, result.hashHex))
        assertFalse(PinHasher.verify("4826", "0".repeat(32), result.hashHex))
    }
}
