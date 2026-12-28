package id.elvano.billing.core.network

import id.elvano.billing.protocol.model.ConsoleType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
data class PairingPayload(
    val version: Int = 1,
    val unitId: String,
    val unitName: String,
    val consoleType: ConsoleType,
    val ip: String,
    val port: Int = 8080,
    val deviceSecret: String
)

object PairingPayloadCodec {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    fun encode(payload: PairingPayload): Result<String> = runCatching {
        require(payload.version == 1)
        require(payload.unitId.matches(Regex("UNIT-0[1-6]")))
        require(payload.port in 1..65535)
        require(payload.deviceSecret.matches(Regex("[0-9a-fA-F]{64}")))
        json.encodeToString(payload)
    }

    fun decode(value: String): Result<PairingPayload> = runCatching {
        json.decodeFromString<PairingPayload>(value).also {
            require(it.version == 1)
            require(it.unitId.matches(Regex("UNIT-0[1-6]")))
            require(it.port in 1..65535)
            require(it.deviceSecret.matches(Regex("[0-9a-fA-F]{64}")))
        }
    }
}
