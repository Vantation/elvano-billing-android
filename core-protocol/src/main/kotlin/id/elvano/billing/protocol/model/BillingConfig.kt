package id.elvano.billing.protocol.model

import kotlinx.serialization.Serializable

@Serializable
data class BillingConfig(
    val warningFiveMinutesMs: Long = 5 * 60_000L,
    val warningOneMinuteMs: Long = 60_000L,
    val openBillingDefaultMaxMinutes: Int = 360,
    val hardCapMinutes: Int = 720,
    val minimumMinutes: Int = 15,
    val roundingStepRupiah: Long = 500L,
    val hourlyRateRupiah: Long = 10_000L
) {
    init {
        require(warningFiveMinutesMs > warningOneMinuteMs && warningOneMinuteMs > 0L)
        require(minimumMinutes > 0)
        require(openBillingDefaultMaxMinutes >= minimumMinutes)
        require(hardCapMinutes >= openBillingDefaultMaxMinutes)
        require(roundingStepRupiah > 0L && hourlyRateRupiah >= 0L)
    }

    val minimumDurationMs: Long get() = minimumMinutes * 60_000L
    val openBillingDefaultMaxMs: Long get() = openBillingDefaultMaxMinutes * 60_000L
    val hardCapMs: Long get() = hardCapMinutes * 60_000L
}
