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
    val warningStage: WarningStage = WarningStage.NONE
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
        warningStage = warningStage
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
    val warningStage: WarningStage
)
