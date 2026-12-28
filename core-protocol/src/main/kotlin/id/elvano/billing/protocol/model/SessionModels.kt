package id.elvano.billing.protocol.model

import kotlinx.serialization.Serializable

@Serializable
data class SessionState(
    val unitId: String,
    val status: SessionStatus = SessionStatus.IDLE,
    val billingMode: BillingMode? = null,
    val consoleType: ConsoleType? = null,
    val startedAtElapsedRealtimeMs: Long? = null,
    val lastResumedAtElapsedRealtimeMs: Long? = null,
    val accumulatedElapsedMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val revision: Long = 0L,
    val finalized: Boolean = false,
    val endReason: SessionEndReason? = null,
    val warningStage: WarningStage = WarningStage.NONE,
    val sessionId: String? = null,
    val parentSessionId: String? = null,
    val packageName: String? = null,
    val hourlyRateIdr: Long = 0L,
    val basePriceIdr: Long = 0L,
    val adjustmentPriceIdr: Long = 0L,
    val totalPriceIdr: Long = 0L,
    val initialDurationMinutes: Int? = null,
    val totalPlannedDurationMinutes: Int? = null,
    val openBillingMaxMinutes: Int? = null,
    val startedAtEpochMs: Long? = null,
    val endedAtEpochMs: Long? = null,
    val recoveryReason: String? = null,
    val paymentMethod: PaymentMethod? = null,
    val bootCount: Long = 0L,
    val lastCommandId: String? = null
) {
    fun currentElapsedMs(nowElapsedRealtimeMs: Long): Long {
        val liveElapsed = if (status == SessionStatus.RUNNING || status == SessionStatus.WARNING) {
            (nowElapsedRealtimeMs - (lastResumedAtElapsedRealtimeMs ?: nowElapsedRealtimeMs)).coerceAtLeast(0L)
        } else 0L
        return accumulatedElapsedMs + liveElapsed
    }

    fun currentRemainingMs(nowElapsedRealtimeMs: Long): Long =
        (totalDurationMs - currentElapsedMs(nowElapsedRealtimeMs)).coerceAtLeast(0L)

    fun toSnapshot(nowElapsedRealtimeMs: Long): SessionSnapshot = SessionSnapshot(
        unitId = unitId,
        status = status,
        billingMode = billingMode,
        consoleType = consoleType,
        elapsedMs = currentElapsedMs(nowElapsedRealtimeMs),
        remainingMs = currentRemainingMs(nowElapsedRealtimeMs),
        totalDurationMs = totalDurationMs,
        revision = revision,
        finalized = finalized,
        endReason = endReason,
        warningStage = warningStage,
        sessionId = sessionId,
        parentSessionId = parentSessionId,
        packageName = packageName,
        hourlyRateIdr = hourlyRateIdr,
        totalPriceIdr = totalPriceIdr,
        plannedDurationMinutes = totalPlannedDurationMinutes,
        startedAtEpochMs = startedAtEpochMs,
        endedAtEpochMs = endedAtEpochMs,
        paymentMethod = paymentMethod
    )
}

@Serializable
data class SessionSnapshot(
    val unitId: String,
    val status: SessionStatus,
    val billingMode: BillingMode?,
    val consoleType: ConsoleType?,
    val elapsedMs: Long,
    val remainingMs: Long,
    val totalDurationMs: Long,
    val revision: Long,
    val finalized: Boolean,
    val endReason: SessionEndReason?,
    val warningStage: WarningStage,
    val sessionId: String? = null,
    val parentSessionId: String? = null,
    val packageName: String? = null,
    val hourlyRateIdr: Long = 0L,
    val totalPriceIdr: Long = 0L,
    val plannedDurationMinutes: Int? = null,
    val startedAtEpochMs: Long? = null,
    val endedAtEpochMs: Long? = null,
    val paymentMethod: PaymentMethod? = null
)

val SessionStatus.isFinal: Boolean
    get() = this == SessionStatus.EXPIRED || this == SessionStatus.STOPPED

val SessionStatus.isActiveRun: Boolean
    get() = this == SessionStatus.RUNNING || this == SessionStatus.WARNING
