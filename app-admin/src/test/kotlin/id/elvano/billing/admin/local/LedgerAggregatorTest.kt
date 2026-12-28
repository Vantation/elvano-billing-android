package id.elvano.billing.admin.local

import id.elvano.billing.admin.local.entity.*
import id.elvano.billing.protocol.model.*
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class LedgerAggregatorTest {
    private fun transaction(id: String = "s1") = SessionTransactionEntity(
        id, null, "UNIT-01", ConsoleType.PS3, BillingMode.FIXED, "60 menit",
        5_000L, 5_000L, 60, 3_600_000L, 1_700_000_000_000L,
        1_700_003_600_000L, SessionStatus.STOPPED, SessionEndReason.ADMIN_STOP, 4L, 1_700_003_600_100L
    )
    private fun event(id: String, method: PaymentMethod, time: Long, key: String) = PaymentLedgerEventEntity(
        id, "s1", if (method == PaymentMethod.UNPAID) PaymentEventType.INITIAL_SETTLEMENT else PaymentEventType.PAYMENT_METHOD_UPDATED,
        method, null, 5_000L, "ADMIN_MANUAL", null, key, time, "ADMIN-HP-01"
    )

    @Test fun noPaymentEventsMeansUnpaid() {
        val row = LedgerAggregator.resolveTransactions(listOf(transaction()), emptyList()).single()
        assertEquals(PaymentMethod.UNPAID, row.effectivePaymentMethod)
        val summary = LedgerAggregator.summarize(0L, Long.MAX_VALUE, listOf(row))
        assertEquals(5_000L, summary.totalUnpaidIdr)
        assertEquals(0L, summary.totalPaidIdr)
    }

    @Test fun latestPaymentMethodOnlyCountsOnce() {
        val events = listOf(event("1", PaymentMethod.UNPAID, 1L, "initial"),
            event("2", PaymentMethod.CASH, 2L, "cash"), event("3", PaymentMethod.QRIS, 3L, "qris"))
        val row = LedgerAggregator.resolveTransactions(listOf(transaction()), events).single()
        assertEquals(PaymentMethod.QRIS, row.effectivePaymentMethod)
        val summary = LedgerAggregator.summarize(0L, Long.MAX_VALUE, listOf(row))
        assertEquals(5_000L, summary.totalPaidIdr)
        assertEquals(0L, summary.totalUnpaidIdr)
        assertEquals(5_000L, summary.breakdownByMethod[PaymentMethod.QRIS])
        assertEquals(0L, summary.breakdownByMethod[PaymentMethod.CASH])
    }

    @Test fun dayBoundsUseExplicitJakartaTimezone() {
        val zone = TimeZone.getTimeZone("Asia/Jakarta")
        val bounds = LedgerAggregator.dayBoundsEpochMs(1_735_689_600_000L, zone)
        val start = java.util.Calendar.getInstance(zone).apply { timeInMillis = bounds.first }
        assertEquals(0, start.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, start.get(java.util.Calendar.MINUTE))
        assertEquals(0, start.get(java.util.Calendar.SECOND))
        assertEquals(0, start.get(java.util.Calendar.MILLISECOND))
        assertEquals(bounds.first + 86_400_000L - 1L, bounds.second)
    }

    @Test fun paymentTransitionAndSnapshotKeysAreIdempotent() {
        assertFalse(LedgerIdempotencyPolicy.shouldAppend(PaymentMethod.QRIS, PaymentMethod.QRIS))
        assertTrue(LedgerIdempotencyPolicy.shouldAppend(PaymentMethod.CASH, PaymentMethod.QRIS))
        assertEquals(LedgerIdempotencyPolicy.initialSnapshotKey("s1", PaymentMethod.CASH),
            LedgerIdempotencyPolicy.initialSnapshotKey("s1", PaymentMethod.CASH))
        assertEquals(LedgerIdempotencyPolicy.snapshotUpdateKey("s1", 7L, PaymentMethod.QRIS),
            LedgerIdempotencyPolicy.snapshotUpdateKey("s1", 7L, PaymentMethod.QRIS))
    }
}
