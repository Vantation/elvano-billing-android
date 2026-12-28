package id.elvano.billing.tv.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import id.elvano.billing.protocol.model.*

@Entity(tableName = "tv_session_checkpoints")
data class TvSessionCheckpointEntity(
    @PrimaryKey val unitId: String,
    val consoleType: ConsoleType? = null,
    val status: SessionStatus = SessionStatus.IDLE,
    val revision: Long = 0L,
    val sessionId: String? = null,
    val parentSessionId: String? = null,
    val billingMode: BillingMode? = null,
    val packageName: String? = null,
    val hourlyRateIdr: Long = 0L,
    val basePriceIdr: Long = 0L,
    val adjustmentPriceIdr: Long = 0L,
    val totalPriceIdr: Long = 0L,
    val initialDurationMinutes: Int? = null,
    val totalPlannedDurationMinutes: Int? = null,
    val openBillingMaxMinutes: Int? = null,
    val startedAtEpochMs: Long? = null,
    val endedAtEpochMs: Long? = null,
    val deadlineElapsedMs: Long? = null,
    val activeRunStartedElapsedMs: Long? = null,
    val accumulatedActiveMs: Long = 0L,
    val remainingMs: Long = 0L,
    val elapsedSessionMs: Long = 0L,
    val warningStage: WarningStage = WarningStage.NONE,
    val endReason: SessionEndReason? = null,
    val recoveryReason: String? = null,
    val paymentMethod: PaymentMethod? = null,
    val bootCount: Long = 0L,
    val finalized: Boolean = false,
    val lastCommandId: String? = null,
    val savedAtElapsedMs: Long,
    val savedAtEpochMs: Long
)
