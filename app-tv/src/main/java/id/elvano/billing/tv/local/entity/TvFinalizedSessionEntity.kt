package id.elvano.billing.tv.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import id.elvano.billing.protocol.model.*

@Entity(tableName = "tv_finalized_sessions")
data class TvFinalizedSessionEntity(
    @PrimaryKey val sessionId: String,
    val unitId: String,
    val consoleType: ConsoleType?,
    val parentSessionId: String?,
    val billingMode: BillingMode?,
    val packageName: String?,
    val hourlyRateIdr: Long,
    val basePriceIdr: Long,
    val adjustmentPriceIdr: Long,
    val totalPriceIdr: Long,
    val totalPlannedDurationMinutes: Int?,
    val elapsedSessionMs: Long,
    val startedAtEpochMs: Long?,
    val endedAtEpochMs: Long?,
    val endReason: SessionEndReason?,
    val initialPaymentMethod: PaymentMethod?,
    val revision: Long,
    val archivedAtEpochMs: Long
)
