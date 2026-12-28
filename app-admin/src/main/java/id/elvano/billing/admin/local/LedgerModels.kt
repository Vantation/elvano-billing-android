package id.elvano.billing.admin.local

import id.elvano.billing.admin.local.entity.*
import id.elvano.billing.protocol.model.PaymentMethod

data class TransactionWithPayment(
    val transaction: SessionTransactionEntity,
    val effectivePaymentMethod: PaymentMethod,
    val paymentHistory: List<PaymentLedgerEventEntity>
)

data class DailyRevenueSummary(
    val dayStartEpochMs: Long,
    val dayEndEpochMs: Long,
    val totalSessions: Int,
    val totalBilledIdr: Long,
    val totalPaidIdr: Long,
    val totalUnpaidIdr: Long,
    val breakdownByMethod: Map<PaymentMethod, Long>
)
