package id.elvano.billing.tv.local

import androidx.room.withTransaction
import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.protocol.model.PaymentMethod
import id.elvano.billing.protocol.model.SessionState
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.tv.data.TvStateCheckpointStore
import id.elvano.billing.tv.local.entity.*
import java.util.UUID

class RoomTvStateCheckpointStore(
    private val database: TvBillingDatabase,
    private val nowElapsedMs: () -> Long,
    private val nowEpochMs: () -> Long,
    private val bootCount: () -> Long = { 0L }
) : TvStateCheckpointStore {
    override suspend fun load(unitId: String): SessionState? {
        val entity = database.billingDao().loadCheckpoint(unitId) ?: return null
        if (entity.bootCount == bootCount()) return TvStateCheckpointMapper.fromEntity(entity)
        val checkpoint = if (entity.status == SessionStatus.RUNNING || entity.status == SessionStatus.WARNING) {
            entity.copy(activeRunStartedElapsedMs = null, accumulatedActiveMs = entity.elapsedSessionMs)
        } else entity
        val machine = SessionStateMachine(unitId)
        machine.restoreCheckpoint(TvStateCheckpointMapper.fromEntity(checkpoint))
        val recovered = machine.handleBootDetected()
        database.billingDao().upsertCheckpoint(
            checkpoint.copy(
                status = recovered.status,
                activeRunStartedElapsedMs = null,
                accumulatedActiveMs = recovered.accumulatedElapsedMs,
                recoveryReason = recovered.recoveryReason ?: "BOOT_COUNT_CHANGED",
                bootCount = bootCount(),
                savedAtElapsedMs = nowElapsedMs(),
                savedAtEpochMs = nowEpochMs()
            )
        )
        return recovered
    }

    override suspend fun save(state: SessionState) {
        database.billingDao().upsertCheckpoint(
            TvStateCheckpointMapper.toEntity(state, nowElapsedMs(), nowEpochMs()).copy(bootCount = bootCount())
        )
    }

    suspend fun archiveFinalizedSession(state: SessionState) {
        val sessionId = state.sessionId?.takeIf(String::isNotBlank) ?: return
        database.withTransaction {
            database.billingDao().insertFinalizedSession(
                TvFinalizedSessionEntity(
                    sessionId, state.unitId, state.consoleType, state.parentSessionId, state.billingMode, state.packageName,
                    state.hourlyRateIdr, state.basePriceIdr, state.adjustmentPriceIdr, state.totalPriceIdr,
                    state.totalPlannedDurationMinutes, state.accumulatedElapsedMs, state.startedAtEpochMs,
                    state.endedAtEpochMs ?: nowEpochMs(), state.endReason, state.paymentMethod, state.revision, nowEpochMs()
                )
            )
            state.paymentMethod?.let { method ->
                database.billingDao().insertPaymentEvent(
                    TvPaymentEventEntity(UUID.randomUUID().toString(), sessionId, method,
                        "INITIAL:$sessionId:${method.name}", nowEpochMs())
                )
            }
        }
    }

    suspend fun recordPaymentMethodUpdate(sessionId: String, method: PaymentMethod, idempotencyKey: String) {
        require(sessionId.isNotBlank() && idempotencyKey.isNotBlank())
        database.billingDao().insertPaymentEvent(
            TvPaymentEventEntity(UUID.randomUUID().toString(), sessionId, method, idempotencyKey, nowEpochMs())
        )
    }
}
