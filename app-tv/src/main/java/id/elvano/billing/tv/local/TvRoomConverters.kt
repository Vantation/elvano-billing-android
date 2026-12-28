package id.elvano.billing.tv.local

import androidx.room.TypeConverter
import id.elvano.billing.protocol.model.*

class TvRoomConverters {
    @TypeConverter fun sessionStatus(value: String?): SessionStatus = enumValueOfOr(value, SessionStatus.IDLE)
    @TypeConverter fun sessionStatus(value: SessionStatus): String = value.name
    @TypeConverter fun billingMode(value: String?): BillingMode? = value?.let { enumValueOfOrNull<BillingMode>(it) }
    @TypeConverter fun billingMode(value: BillingMode?): String? = value?.name
    @TypeConverter fun consoleType(value: String?): ConsoleType? = value?.let { enumValueOfOrNull<ConsoleType>(it) }
    @TypeConverter fun consoleType(value: ConsoleType?): String? = value?.name
    @TypeConverter fun warningStage(value: String?): WarningStage = enumValueOfOr(value, WarningStage.NONE)
    @TypeConverter fun warningStage(value: WarningStage): String = value.name
    @TypeConverter fun endReason(value: String?): SessionEndReason? = value?.let { enumValueOfOrNull<SessionEndReason>(it) }
    @TypeConverter fun endReason(value: SessionEndReason?): String? = value?.name
    @TypeConverter fun paymentMethod(value: String?): PaymentMethod? = value?.let { enumValueOfOrNull<PaymentMethod>(it) }
    @TypeConverter fun paymentMethod(value: PaymentMethod?): String? = value?.name

    private inline fun <reified T : Enum<T>> enumValueOfOr(value: String?, fallback: T): T =
        value?.let { enumValueOfOrNull<T>(it) } ?: fallback
    private inline fun <reified T : Enum<T>> enumValueOfOrNull(value: String): T? =
        runCatching { enumValueOf<T>(value) }.getOrNull()
}
