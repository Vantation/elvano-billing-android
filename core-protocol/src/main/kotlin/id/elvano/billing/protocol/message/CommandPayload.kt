package id.elvano.billing.protocol.message

import id.elvano.billing.protocol.model.BillingMode
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.SessionEndReason
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@JsonClassDiscriminator("action")
sealed interface CommandPayload {
    val commandId: String

    @Serializable
    @SerialName("START")
    data class Start(
        override val commandId: String,
        val unitId: String,
        val billingMode: BillingMode,
        val consoleType: ConsoleType,
        val durationMinutes: Int? = null
    ) : CommandPayload

    @Serializable
    @SerialName("PAUSE")
    data class Pause(override val commandId: String) : CommandPayload

    @Serializable
    @SerialName("RESUME")
    data class Resume(override val commandId: String) : CommandPayload

    @Serializable
    @SerialName("CONFIRM_RECOVERY")
    data class ConfirmRecovery(override val commandId: String) : CommandPayload

    @Serializable
    @SerialName("EXTEND")
    data class Extend(override val commandId: String, val additionalMinutes: Int) : CommandPayload

    @Serializable
    @SerialName("REDUCE")
    data class Reduce(override val commandId: String, val minutes: Int) : CommandPayload

    @Serializable
    @SerialName("STOP")
    data class Stop(
        override val commandId: String,
        val reason: SessionEndReason = SessionEndReason.ADMIN_STOP
    ) : CommandPayload

    @Serializable
    @SerialName("RESET_TO_IDLE")
    data class ResetToIdle(override val commandId: String) : CommandPayload
}
