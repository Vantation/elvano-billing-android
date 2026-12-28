package id.elvano.billing.admin.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import id.elvano.billing.protocol.model.*

@Entity(tableName = "session_transactions", indices = [Index("unitId"), Index("startedAtEpochMs"), Index("endedAtEpochMs")])
data class SessionTransactionEntity(
    @PrimaryKey val sessionId: String,
    val parentSessionId: String?,
    val unitId: String,
    val consoleType: ConsoleType,
    val billingMode: BillingMode,
    val packageName: String,
    val hourlyRateIdr: Long,
    val totalPriceIdr: Long,
    val plannedDurationMinutes: Int?,
    val actualElapsedMs: Long,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val finalStatus: SessionStatus,
    val endReason: SessionEndReason,
    val finalRevision: Long,
    val recordedAtEpochMs: Long
)
