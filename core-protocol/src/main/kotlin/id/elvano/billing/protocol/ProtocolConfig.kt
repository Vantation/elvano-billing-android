package id.elvano.billing.protocol

import kotlinx.serialization.json.Json

object ProtocolConfig {
    const val VERSION: Int = 1
    const val DEFAULT_PORT: Int = 8080
    const val WEBSOCKET_PATH: String = "/ws"
    const val NSD_SERVICE_TYPE: String = "_elvano._tcp."

    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}
