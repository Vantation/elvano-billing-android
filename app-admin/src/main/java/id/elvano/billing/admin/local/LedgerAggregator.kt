package id.elvano.billing.admin.local

import id.elvano.billing.admin.local.entity.*
import id.elvano.billing.protocol.model.PaymentMethod
import java.util.Calendar
import java.util.TimeZone

object LedgerAggregator {
    fun resolveTransactions(
        transactions: List<SessionTransactionEntity>,
        events: List<PaymentLedgerEventEntity>
    ): List<TransactionWithPayment> {
        val bySession = events.groupBy { it.sessionId }
        return transactions.map { transaction ->
            val history = bySession[transaction.sessionId].orEmpty()
                .sortedWith(compareBy<PaymentLedgerEventEntity> { it.createdAtEpochMs }.thenBy { it.eventId })
            TransactionWithPayment(transaction, history.lastOrNull()?.paymentMethod ?: PaymentMethod.UNPAID, history)
        }
    }

    fun summarize(
        dayStartEpochMs: Long,
        dayEndEpochMs: Long,
        rows: List<TransactionWithPayment>
    ): DailyRevenueSummary {
        val breakdown = PaymentMethod.values().associateWith { 0L }.toMutableMap()
        var billed = 0L
        var paid = 0L
        var unpaid = 0L
        rows.forEach { row ->
            val amount = row.transaction.totalPriceIdr.coerceAtLeast(0L)
            billed += amount
            val method = row.effectivePaymentMethod
            breakdown[method] = (breakdown[method] ?: 0L) + amount
            if (method == PaymentMethod.UNPAID) unpaid += amount else paid += amount
        }
        return DailyRevenueSummary(dayStartEpochMs, dayEndEpochMs, rows.size, billed, paid, unpaid, breakdown)
    }

    fun dayBoundsEpochMs(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        return start to (calendar.timeInMillis - 1L)
    }
}
