package id.elvano.billing.admin.local

import id.elvano.billing.admin.local.entity.PaymentLedgerEventEntity
import id.elvano.billing.admin.local.entity.SessionTransactionEntity
import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.PaymentMethod
import kotlinx.coroutines.flow.Flow

interface AdminLedgerRepository {
    suspend fun archiveFinalizedSnapshot(snapshot: WsMessage.StateSnapshot, clientId: String, nowEpochMs: Long): Result<Boolean>
    suspend fun updatePaymentMethod(
        sessionId: String, newMethod: PaymentMethod, source: String, clientId: String,
        nowEpochMs: Long, note: String? = null, idempotencyKey: String? = null
    ): Result<Unit>
    fun observeDailyTransactions(dayStartEpochMs: Long, dayEndEpochMs: Long): Flow<List<TransactionWithPayment>>
    fun observeDailySummary(dayStartEpochMs: Long, dayEndEpochMs: Long): Flow<DailyRevenueSummary>
}
