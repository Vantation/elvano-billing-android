package id.elvano.billing.protocol.model

import kotlinx.serialization.Serializable

@Serializable
enum class SessionStatus { IDLE, RUNNING, WARNING, PAUSED, PAUSED_RECOVERY, EXPIRED, STOPPED }

@Serializable
enum class BillingMode { FIXED, OPEN }

@Serializable
enum class ConsoleType { PS3, PS4 }

@Serializable
enum class WarningStage { NONE, FIVE_MINUTES, ONE_MINUTE }

@Serializable
enum class SessionEndReason { TIME_EXPIRED, USER_STOP, ADMIN_STOP, ADMIN_RESET, RECOVERY_ABORTED }

@Serializable
enum class PaymentMethod { CASH, TRANSFER, QRIS, UNPAID, BANK_TRANSFER, OTHER }

@Serializable
enum class ErrorCode {
    INVALID_COMMAND, INVALID_STATE, SESSION_FINALIZED, SESSION_NOT_FOUND,
    INVALID_DURATION, DURATION_LIMIT_EXCEEDED, REDUCTION_EXCEEDS_REMAINING,
    DUPLICATE_COMMAND, AUTHENTICATION_FAILED, PROTOCOL_VERSION_MISMATCH,
    INVALID_JSON, STALE_REVISION, UNAUTHORIZED, UNSUPPORTED_PROTOCOL_VERSION,
    INTERNAL_ERROR
}
