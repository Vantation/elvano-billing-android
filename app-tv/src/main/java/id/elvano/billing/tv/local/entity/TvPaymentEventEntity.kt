package id.elvano.billing.tv.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import id.elvano.billing.protocol.model.PaymentMethod

@Entity(
    tableName = "tv_payment_events",
    foreignKeys = [ForeignKey(entity = TvFinalizedSessionEntity::class, parentColumns = ["sessionId"], childColumns = ["sessionId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("sessionId"), Index(value = ["idempotencyKey"], unique = true)]
)
data class TvPaymentEventEntity(
    @PrimaryKey val eventId: String,
    val sessionId: String,
    val paymentMethod: PaymentMethod,
    val idempotencyKey: String,
    val recordedAtEpochMs: Long
)
