package id.elvano.billing.core.network

import id.elvano.billing.protocol.model.ConsoleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingPayloadTest {
    @Test fun roundTripsPairingPayload() {
        val payload = PairingPayload(
            unitId = "UNIT-01",
            unitName = "Elvano Unit 01",
            consoleType = ConsoleType.PS4,
            ip = "192.168.1.20",
            deviceSecret = "a".repeat(64)
        )
        val encoded = PairingPayloadCodec.encode(payload).getOrThrow()
        assertEquals(payload, PairingPayloadCodec.decode(encoded).getOrThrow())
    }

    @Test fun rejectsInvalidSecretAndUnit() {
        val invalid = PairingPayload(
            unitId = "UNIT-07",
            unitName = "Bad",
            consoleType = ConsoleType.PS3,
            ip = "192.168.1.20",
            deviceSecret = "bad"
        )
        assertTrue(PairingPayloadCodec.encode(invalid).isFailure)
    }
}
