package id.elvano.billing.admin.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import id.elvano.billing.admin.local.PaymentEventType
import id.elvano.billing.protocol.model.PaymentMethod

@Entity(
    tableName = "payment_ledger_events",
    foreignKeys = [ForeignKey(entity = SessionTransactionEntity::class, parentColumns = ["sessionId"], childColumns = ["sessionId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("sessionId"), Index(value = ["idempotencyKey"], unique = true), Index("createdAtEpochMs")]
)
data class PaymentLedgerEventEntity(
    @PrimaryKey val eventId: String,
    val sessionId: String,
    val eventType: PaymentEventType,
    val paymentMethod: PaymentMethod,
    val previousPaymentMethod: PaymentMethod?,
    val amountIdr: Long,
    val source: String,
    val note: String?,
    val idempotencyKey: String,
    val createdAtEpochMs: Long,
    val clientId: String
)
