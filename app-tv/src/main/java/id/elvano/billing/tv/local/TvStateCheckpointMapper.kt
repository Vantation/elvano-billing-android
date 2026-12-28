package id.elvano.billing.tv.local

import id.elvano.billing.protocol.model.*
import id.elvano.billing.tv.local.entity.TvSessionCheckpointEntity

object TvStateCheckpointMapper {
    fun toEntity(state: SessionState, nowElapsedMs: Long, nowEpochMs: Long): TvSessionCheckpointEntity {
        val remaining = state.currentRemainingMs(nowElapsedMs)
        val elapsed = state.currentElapsedMs(nowElapsedMs)
        val active = state.status.isActiveRun
        return TvSessionCheckpointEntity(
            unitId = state.unitId, consoleType = state.consoleType, status = state.status, revision = state.revision,
            sessionId = state.sessionId, parentSessionId = state.parentSessionId, billingMode = state.billingMode,
            packageName = state.packageName, hourlyRateIdr = state.hourlyRateIdr, basePriceIdr = state.basePriceIdr,
            adjustmentPriceIdr = state.adjustmentPriceIdr, totalPriceIdr = state.totalPriceIdr,
            initialDurationMinutes = state.initialDurationMinutes, totalPlannedDurationMinutes = state.totalPlannedDurationMinutes,
            openBillingMaxMinutes = state.openBillingMaxMinutes, startedAtEpochMs = state.startedAtEpochMs,
            endedAtEpochMs = state.endedAtEpochMs,
            deadlineElapsedMs = if (active) nowElapsedMs + remaining else null,
            activeRunStartedElapsedMs = state.lastResumedAtElapsedRealtimeMs,
            accumulatedActiveMs = if (active) elapsed else state.accumulatedElapsedMs,
            remainingMs = remaining, elapsedSessionMs = elapsed, warningStage = state.warningStage,
            endReason = state.endReason, recoveryReason = state.recoveryReason, paymentMethod = state.paymentMethod,
            bootCount = state.bootCount, finalized = state.finalized, lastCommandId = state.lastCommandId,
            savedAtElapsedMs = nowElapsedMs, savedAtEpochMs = nowEpochMs
        )
    }

    fun fromEntity(entity: TvSessionCheckpointEntity): SessionState {
        val activeAtSave = entity.status.isActiveRun
        val priorAccumulated = if (activeAtSave && entity.activeRunStartedElapsedMs != null) {
            (entity.elapsedSessionMs - (entity.savedAtElapsedMs - entity.activeRunStartedElapsedMs).coerceAtLeast(0L)).coerceAtLeast(0L)
        } else entity.accumulatedActiveMs
        val accumulated = if (entity.status == SessionStatus.PAUSED_RECOVERY) entity.elapsedSessionMs else priorAccumulated
        val total = entity.elapsedSessionMs + entity.remainingMs
        return SessionState(
            unitId = entity.unitId, status = entity.status, billingMode = entity.billingMode, consoleType = entity.consoleType,
            startedAtElapsedRealtimeMs = entity.activeRunStartedElapsedMs?.minus(priorAccumulated),
            lastResumedAtElapsedRealtimeMs = entity.activeRunStartedElapsedMs, accumulatedElapsedMs = accumulated,
            totalDurationMs = total, revision = entity.revision, finalized = entity.finalized, endReason = entity.endReason,
            warningStage = entity.warningStage, sessionId = entity.sessionId, parentSessionId = entity.parentSessionId,
            packageName = entity.packageName, hourlyRateIdr = entity.hourlyRateIdr, basePriceIdr = entity.basePriceIdr,
            adjustmentPriceIdr = entity.adjustmentPriceIdr, totalPriceIdr = entity.totalPriceIdr,
            initialDurationMinutes = entity.initialDurationMinutes, totalPlannedDurationMinutes = entity.totalPlannedDurationMinutes,
            openBillingMaxMinutes = entity.openBillingMaxMinutes, startedAtEpochMs = entity.startedAtEpochMs,
            endedAtEpochMs = entity.endedAtEpochMs, recoveryReason = entity.recoveryReason, paymentMethod = entity.paymentMethod,
            bootCount = entity.bootCount, lastCommandId = entity.lastCommandId
        )
    }
}
