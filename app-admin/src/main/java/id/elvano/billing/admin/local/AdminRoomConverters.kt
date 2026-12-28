package id.elvano.billing.admin.local

import androidx.room.TypeConverter
import id.elvano.billing.protocol.model.*

enum class PaymentEventType { INITIAL_SETTLEMENT, PAYMENT_METHOD_UPDATED }

class AdminRoomConverters {
    @TypeConverter fun status(v: String?): SessionStatus = safeEnum(v, SessionStatus.IDLE)
    @TypeConverter fun status(v: SessionStatus): String = v.name
    @TypeConverter fun billing(v: String?): BillingMode = safeEnum(v, BillingMode.FIXED)
    @TypeConverter fun billing(v: BillingMode): String = v.name
    @TypeConverter fun console(v: String?): ConsoleType = safeEnum(v, ConsoleType.PS3)
    @TypeConverter fun console(v: ConsoleType): String = v.name
    @TypeConverter fun reason(v: String?): SessionEndReason = safeEnum(v, SessionEndReason.ADMIN_STOP)
    @TypeConverter fun reason(v: SessionEndReason): String = v.name
    @TypeConverter fun payment(v: String?): PaymentMethod = safeEnum(v, PaymentMethod.UNPAID)
    @TypeConverter fun payment(v: PaymentMethod): String = v.name
    @TypeConverter fun event(v: String?): PaymentEventType = safeEnum(v, PaymentEventType.INITIAL_SETTLEMENT)
    @TypeConverter fun event(v: PaymentEventType): String = v.name
    private inline fun <reified T : Enum<T>> safeEnum(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
