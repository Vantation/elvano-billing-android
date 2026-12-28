package id.elvano.billing.admin.local

import androidx.room.TypeConverter
import id.elvano.billing.protocol.model.*

enum class PaymentEventType { INITIAL_SETTLEMENT, PAYMENT_METHOD_UPDATED }

class AdminRoomConverters {
    @TypeConverter fun status(v: String?): SessionStatus = enum(v, SessionStatus.IDLE)
    @TypeConverter fun status(v: SessionStatus): String = v.name
    @TypeConverter fun billing(v: String?): BillingMode = enum(v, BillingMode.FIXED)
    @TypeConverter fun billing(v: BillingMode): String = v.name
    @TypeConverter fun console(v: String?): ConsoleType = enum(v, ConsoleType.PS3)
    @TypeConverter fun console(v: ConsoleType): String = v.name
    @TypeConverter fun reason(v: String?): SessionEndReason = enum(v, SessionEndReason.ADMIN_STOP)
    @TypeConverter fun reason(v: SessionEndReason): String = v.name
    @TypeConverter fun payment(v: String?): PaymentMethod = enum(v, PaymentMethod.UNPAID)
    @TypeConverter fun payment(v: PaymentMethod): String = v.name
    @TypeConverter fun event(v: String?): PaymentEventType = enum(v, PaymentEventType.INITIAL_SETTLEMENT)
    @TypeConverter fun event(v: PaymentEventType): String = v.name
    private inline fun <reified T : Enum<T>> enum(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
