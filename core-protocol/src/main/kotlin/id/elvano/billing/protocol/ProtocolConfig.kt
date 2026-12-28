package id.elvano.billing.protocol

import kotlinx.serialization.json.Json

object ProtocolConfig {
    const val VERSION: Int = 1
    const val DEFAULT_PORT: Int = 8080
    const val WEBSOCKET_PATH: String = "/ws"
    const val NSD_SERVICE_TYPE: String = "_elvano._tcp."
    const val HEARTBEAT_INTERVAL_MS: Long = 4_000L
    const val HEARTBEAT_TIMEOUT_MS: Long = 12_000L
    const val AUTH_TIMEOUT_MS: Long = 5_000L
    const val COMMAND_ACK_TIMEOUT_MS: Long = 5_000L
    const val CHECKPOINT_INTERVAL_MS: Long = 10_000L

    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}
