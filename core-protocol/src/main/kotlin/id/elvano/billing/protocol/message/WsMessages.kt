package id.elvano.billing.protocol.message

import id.elvano.billing.protocol.model.ErrorCode
import id.elvano.billing.protocol.model.SessionSnapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface WsMessage {
    @Serializable @SerialName("AUTH_CHALLENGE")
    data class AuthChallenge(val nonce: String, val protocolVersion: Int, val unitId: String = "") : WsMessage

    @Serializable @SerialName("AUTH_RESPONSE")
    data class AuthResponse(
        val nonce: String,
        val unitId: String = "",
        val clientId: String = "",
        val clientEpochMs: Long = 0L,
        val signature: String = "",
        val pin: String = ""
    ) : WsMessage {
        constructor(pin: String, nonce: String) : this(nonce = nonce, signature = pin, pin = pin)
    }

    @Serializable @SerialName("AUTH_RESULT")
    data class AuthResult(
        val accepted: Boolean,
        val sessionToken: String? = null,
        val message: String? = null,
        val bootCount: Long = 0L,
        val serverElapsedRealtimeMs: Long = 0L,
        val serverEpochMs: Long = 0L
    ) : WsMessage

    @Serializable @SerialName("COMMAND")
    data class Command(val payload: CommandPayload) : WsMessage

    @Serializable @SerialName("STATE_SNAPSHOT")
    data class StateSnapshot(val snapshot: SessionSnapshot, val ackCommandId: String? = null) : WsMessage

    @Serializable @SerialName("COMMAND_REJECTED")
    data class CommandRejected(val commandId: String, val code: ErrorCode, val message: String) : WsMessage

    @Serializable @SerialName("SYNC_REQUEST")
    data class SyncRequest(val knownRevision: Long? = null) : WsMessage

    @Serializable @SerialName("HEARTBEAT_PING")
    data class HeartbeatPing(val nonce: Long, val sentAtElapsedRealtimeMs: Long, val sentAtEpochMs: Long = 0L) : WsMessage

    @Serializable @SerialName("HEARTBEAT_PONG")
    data class HeartbeatPong(
        val nonce: Long,
        val receivedAtElapsedRealtimeMs: Long,
        val echoSentAtEpochMs: Long = 0L,
        val serverEpochMs: Long = 0L
    ) : WsMessage

    @Serializable @SerialName("ERROR")
    data class Error(val code: ErrorCode, val message: String) : WsMessage
}
