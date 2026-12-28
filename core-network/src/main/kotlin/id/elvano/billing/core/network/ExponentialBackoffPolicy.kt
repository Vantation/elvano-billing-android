package id.elvano.billing.core.network

class ExponentialBackoffPolicy(
    private val random: (Double) -> Double = { value -> kotlin.random.Random.nextDouble() },
    private val jitterRatio: Double = 0.2
) {
    private val delays = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
    private var attempt = 0

    init { require(jitterRatio in 0.0..1.0) }

    @Synchronized
    fun nextDelayMs(): Long {
        val base = delays[attempt.coerceAtMost(delays.lastIndex)]
        attempt++
        val sample = random(1.0).coerceIn(0.0, 1.0)
        val factor = 1.0 - jitterRatio + sample * jitterRatio * 2.0
        return (base * factor).toLong().coerceAtLeast(0L)
    }

    @Synchronized
    fun delayForAttempt(attempt: Int): Long {
        require(attempt >= 0)
        val base = delays[attempt.coerceAtMost(delays.lastIndex)]
        val sample = random(1.0).coerceIn(0.0, 1.0)
        return (base * (1.0 - jitterRatio + sample * jitterRatio * 2.0)).toLong()
    }

    @Synchronized
    fun reset() { attempt = 0 }
}
