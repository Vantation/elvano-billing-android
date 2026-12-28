package id.elvano.billing.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class ExponentialBackoffPolicyTest {
    @Test fun progressesToFifteenSecondCapAndResets() {
        val policy = ExponentialBackoffPolicy(random = { 0.5 })
        assertEquals(1_000L, policy.nextDelayMs())
        assertEquals(2_000L, policy.nextDelayMs())
        assertEquals(4_000L, policy.nextDelayMs())
        assertEquals(8_000L, policy.nextDelayMs())
        assertEquals(15_000L, policy.nextDelayMs())
        assertEquals(15_000L, policy.nextDelayMs())
        policy.reset()
        assertEquals(1_000L, policy.nextDelayMs())
    }

    @Test fun jitterStaysWithinTwentyPercent() {
        val low = ExponentialBackoffPolicy(random = { 0.0 }).nextDelayMs()
        val high = ExponentialBackoffPolicy(random = { 1.0 }).nextDelayMs()
        assertEquals(800L, low)
        assertEquals(1_200L, high)
    }
}
