package id.elvano.billing.admin.local

import androidx.room.withTransaction
import id.elvano.billing.admin.local.entity.PaymentLedgerEventEntity
import id.elvano.billing.admin.local.entity.SessionTransactionEntity
import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class RoomAdminLedgerRepository(private val database: AdminBillingDatabase) : AdminLedgerRepository {
    private val dao get() = database.ledger()

    override suspend fun archiveFinalizedSnapshot(snapshot: WsMessage.StateSnapshot, clientId: String, nowEpochMs: Long): Result<Boolean> = runCatching {
        val s = snapshot.snapshot
        val sessionId = s.sessionId?.takeIf { it.isNotBlank() }
            ?: error("Snapshot belum memiliki sessionId")
        val billingMode = requireNotNull(s.billingMode) { "Snapshot belum memiliki billingMode" }
        val endReason = requireNotNull(s.endReason) { "Snapshot belum memiliki endReason" }
        require(s.finalized && s.status.isFinal) { "Snapshot belum final" }
        database.withTransaction {
            val inserted = dao.insertSessionTransaction(
                SessionTransactionEntity(
                    sessionId = sessionId, parentSessionId = s.parentSessionId,
                    unitId = s.unitId, consoleType = s.consoleType ?: ConsoleType.PS3,
                    billingMode = billingMode, packageName = s.packageName.orEmpty(),
                    hourlyRateIdr = s.hourlyRateIdr, totalPriceIdr = s.totalPriceIdr,
                    plannedDurationMinutes = s.plannedDurationMinutes, actualElapsedMs = s.elapsedMs,
                    startedAtEpochMs = s.startedAtEpochMs ?: nowEpochMs, endedAtEpochMs = s.endedAtEpochMs ?: nowEpochMs,
                    finalStatus = s.status, endReason = endReason, finalRevision = s.revision, recordedAtEpochMs = nowEpochMs
                )
            )
            val method = s.paymentMethod
            if (method != null) {
                val latest = dao.getLatestPaymentEvent(sessionId)
                when {
                    latest == null -> dao.insertPaymentEvent(event(
                        sessionId, PaymentEventType.INITIAL_SETTLEMENT, method, null, s.totalPriceIdr,
                        "TV_SNAPSHOT", LedgerIdempotencyPolicy.initialSnapshotKey(s.sessionId, method), clientId, nowEpochMs
                    ))
                    latest.paymentMethod != method && latest.source !in setOf("ADMIN_RESET", "ADMIN_MANUAL") -> {
                        val key = LedgerIdempotencyPolicy.snapshotUpdateKey(sessionId, s.revision, method)
                        if (latest.idempotencyKey != key) dao.insertPaymentEvent(event(
                            s.sessionId, PaymentEventType.PAYMENT_METHOD_UPDATED, method, latest.paymentMethod,
                            s.totalPriceIdr, "TV_SNAPSHOT", key, clientId, nowEpochMs
                        ))
                    }
                }
            }
            inserted != -1L
        }
    }

    override suspend fun updatePaymentMethod(
        sessionId: String, newMethod: PaymentMethod, source: String, clientId: String,
        nowEpochMs: Long, note: String?, idempotencyKey: String?
    ): Result<Unit> = runCatching {
        require(source in setOf("TV_SNAPSHOT", "ADMIN_RESET", "ADMIN_MANUAL"))
        database.withTransaction {
            val transaction = requireNotNull(dao.getSessionTransaction(sessionId)) { "Transaksi $sessionId belum diarsipkan" }
            val latest = dao.getLatestPaymentEvent(sessionId)
            val previous = latest?.paymentMethod
            if (LedgerIdempotencyPolicy.shouldAppend(previous, newMethod)) {
                val type = if (latest == null) PaymentEventType.INITIAL_SETTLEMENT else PaymentEventType.PAYMENT_METHOD_UPDATED
                val key = idempotencyKey ?: "PAYMENT:$sessionId:${newMethod.name}:$nowEpochMs"
                dao.insertPaymentEvent(event(sessionId, type, newMethod, previous, transaction.totalPriceIdr, source, key, clientId, nowEpochMs, note))
            }
        }
    }

    override fun observeDailyTransactions(dayStartEpochMs: Long, dayEndEpochMs: Long): Flow<List<TransactionWithPayment>> =
        combine(dao.observeTransactionsInRange(dayStartEpochMs, dayEndEpochMs),
            dao.observePaymentEventsInRange(dayStartEpochMs, dayEndEpochMs)) { transactions, events ->
            LedgerAggregator.resolveTransactions(transactions, events)
        }

    override fun observeDailySummary(dayStartEpochMs: Long, dayEndEpochMs: Long): Flow<DailyRevenueSummary> =
        observeDailyTransactions(dayStartEpochMs, dayEndEpochMs).map {
            LedgerAggregator.summarize(dayStartEpochMs, dayEndEpochMs, it)
        }

    private fun event(
        sessionId: String, type: PaymentEventType, method: PaymentMethod, previous: PaymentMethod?,
        amount: Long, source: String, key: String, clientId: String, now: Long, note: String? = null
    ) = PaymentLedgerEventEntity(UUID.randomUUID().toString(), sessionId, type, method, previous, amount, source, note, key, now, clientId)
}
