package id.elvano.billing.core.network

import kotlin.random.Random

class ExponentialBackoffPolicy(
    private val baseDelayMs: Long = 1_000L,
    private val maxDelayMs: Long = 15_000L,
    private val jitterRatio: Double = 0.2,
    private val random: Random = Random.Default
) {
    init {
        require(baseDelayMs > 0L && maxDelayMs >= baseDelayMs)
        require(jitterRatio in 0.0..1.0)
    }

    fun delayForAttempt(attempt: Int): Long {
        require(attempt >= 0)
        val multiplier = 1L shl attempt.coerceAtMost(30)
        val raw = (baseDelayMs * multiplier).coerceAtMost(maxDelayMs)
        val spread = (raw * jitterRatio).toLong()
        if (spread == 0L) return raw
        return (raw - spread + random.nextLong(spread * 2L + 1L)).coerceIn(0L, maxDelayMs)
    }

    fun reset() = Unit
}
