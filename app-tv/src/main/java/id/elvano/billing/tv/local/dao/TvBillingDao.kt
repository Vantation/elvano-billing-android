package id.elvano.billing.tv.local.dao

import androidx.room.*
import id.elvano.billing.tv.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TvBillingDao {
    @Query("SELECT * FROM tv_session_checkpoints WHERE unitId = :unitId LIMIT 1")
    suspend fun loadCheckpoint(unitId: String): TvSessionCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(entity: TvSessionCheckpointEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFinalizedSession(entity: TvFinalizedSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPaymentEvent(entity: TvPaymentEventEntity): Long

    @Query("SELECT * FROM tv_finalized_sessions ORDER BY archivedAtEpochMs DESC LIMIT :limit")
    fun observeFinalizedSessions(limit: Int = 100): Flow<List<TvFinalizedSessionEntity>>

    @Query("SELECT * FROM tv_payment_events WHERE sessionId = :sessionId ORDER BY recordedAtEpochMs ASC, eventId ASC")
    fun observePaymentEventsForSession(sessionId: String): Flow<List<TvPaymentEventEntity>>

    @Query("SELECT * FROM tv_payment_events WHERE sessionId = :sessionId ORDER BY recordedAtEpochMs ASC, eventId ASC")
    suspend fun getPaymentEventsForSession(sessionId: String): List<TvPaymentEventEntity>

    @Query("SELECT * FROM tv_processed_commands WHERE commandId = :commandId LIMIT 1")
    suspend fun getProcessedCommand(commandId: String): TvProcessedCommandEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProcessedCommand(entity: TvProcessedCommandEntity)

    @Query("DELETE FROM tv_processed_commands WHERE commandId NOT IN (SELECT commandId FROM tv_processed_commands ORDER BY createdAtEpochMs DESC LIMIT :keepCount)")
    suspend fun pruneOldProcessedCommands(keepCount: Int = 256)
}
