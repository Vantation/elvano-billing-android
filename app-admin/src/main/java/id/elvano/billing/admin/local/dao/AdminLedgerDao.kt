package id.elvano.billing.admin.local.dao

import androidx.room.*
import id.elvano.billing.admin.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminLedgerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSessionTransaction(entity: SessionTransactionEntity): Long
    @Query("SELECT * FROM session_transactions WHERE sessionId = :sessionId LIMIT 1") suspend fun getSessionTransaction(sessionId: String): SessionTransactionEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPaymentEvent(entity: PaymentLedgerEventEntity): Long
    @Query("SELECT * FROM payment_ledger_events WHERE sessionId = :sessionId ORDER BY createdAtEpochMs ASC, eventId ASC") suspend fun getPaymentEventsForSession(sessionId: String): List<PaymentLedgerEventEntity>
    @Query("SELECT * FROM payment_ledger_events WHERE sessionId = :sessionId ORDER BY createdAtEpochMs DESC, rowid DESC LIMIT 1") suspend fun getLatestPaymentEvent(sessionId: String): PaymentLedgerEventEntity?
    @Query("SELECT * FROM session_transactions WHERE endedAtEpochMs >= :startEpochMs AND endedAtEpochMs <= :endEpochMs ORDER BY endedAtEpochMs DESC") fun observeTransactionsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<SessionTransactionEntity>>
    @Query("SELECT * FROM payment_ledger_events WHERE sessionId IN (SELECT sessionId FROM session_transactions WHERE endedAtEpochMs >= :startEpochMs AND endedAtEpochMs <= :endEpochMs) ORDER BY createdAtEpochMs ASC, eventId ASC") fun observePaymentEventsInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<PaymentLedgerEventEntity>>
}
