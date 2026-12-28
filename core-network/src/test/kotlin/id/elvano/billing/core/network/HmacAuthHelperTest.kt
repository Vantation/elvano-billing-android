package id.elvano.billing.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HmacAuthHelperTest {
    @Test fun generatedValuesHaveExpectedLengths() {
        assertTrue(HmacAuthHelper.createNonce().matches(Regex("[0-9a-f]{32}")))
        assertTrue(HmacAuthHelper.createSecret().matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun signatureBindsAllChallengeFields() {
        val secret = HmacAuthHelper.createSecret()
        val signature = HmacAuthHelper.sign(secret, "nonce", "UNIT-01", "admin-1", 1234L)
        assertTrue(HmacAuthHelper.verify(secret, "nonce", "UNIT-01", "admin-1", 1234L, signature))
        assertFalse(HmacAuthHelper.verify(secret, "nonce", "UNIT-02", "admin-1", 1234L, signature))
        assertFalse(HmacAuthHelper.verify(secret, "nonce", "UNIT-01", "admin-2", 1234L, signature))
        assertFalse(HmacAuthHelper.verify(secret, "nonce", "UNIT-01", "admin-1", 1235L, signature))
    }
}
