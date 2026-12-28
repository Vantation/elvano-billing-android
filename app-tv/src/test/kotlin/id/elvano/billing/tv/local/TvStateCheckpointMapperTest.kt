package id.elvano.billing.tv.local

import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.protocol.model.*
import id.elvano.billing.tv.local.entity.TvSessionCheckpointEntity
import org.junit.Assert.*
import org.junit.Test

class TvStateCheckpointMapperTest {
    @Test fun runningCheckpointFreezesRemainingAndElapsed() {
        val state = SessionState(
            unitId = "UNIT-01", status = SessionStatus.RUNNING,
            lastResumedAtElapsedRealtimeMs = 1_000L, accumulatedElapsedMs = 2_000L,
            totalDurationMs = 20_000L
        )
        val entity = TvStateCheckpointMapper.toEntity(state, 6_000L, 100_000L)
        assertEquals(15_000L, entity.remainingMs)
        assertEquals(7_000L, entity.elapsedSessionMs)
        assertEquals(7_000L, entity.accumulatedActiveMs)
    }

    @Test fun rebootRecoveryUsesFrozenRemainingTime() {
        val state = SessionState(
            unitId = "UNIT-01", status = SessionStatus.RUNNING,
            lastResumedAtElapsedRealtimeMs = 1_000L, accumulatedElapsedMs = 2_000L,
            totalDurationMs = 20_000L
        )
        val entity = TvStateCheckpointMapper.toEntity(state, 6_000L, 100_000L)
            .copy(status = SessionStatus.PAUSED_RECOVERY, activeRunStartedElapsedMs = null,
                accumulatedActiveMs = 7_000L, bootCount = 2L)
        val restored = TvStateCheckpointMapper.fromEntity(entity)
        val machine = SessionStateMachine("UNIT-01")
        machine.restoreCheckpoint(restored)
        val recovered = machine.handleBootDetected()
        assertEquals(SessionStatus.PAUSED_RECOVERY, recovered.status)
        assertEquals(13_000L, recovered.currentRemainingMs(9_999L))
    }

    @Test fun sameBootRetainsElapsedRealtimeAnchor() {
        val state = SessionState(unitId = "UNIT-01", status = SessionStatus.RUNNING,
            lastResumedAtElapsedRealtimeMs = 1_000L, accumulatedElapsedMs = 2_000L, totalDurationMs = 20_000L)
        val entity = TvStateCheckpointMapper.toEntity(state, 6_000L, 100_000L)
        val restored = TvStateCheckpointMapper.fromEntity(entity)
        assertEquals(1_000L, restored.lastResumedAtElapsedRealtimeMs)
        assertEquals(2_000L, restored.accumulatedElapsedMs)
        assertEquals(20_000L, restored.totalDurationMs)
        assertEquals(7_000L, restored.currentElapsedMs(6_000L))
    }

    @Test fun corruptEnumsFallBackSafely() {
        val converters = TvRoomConverters()
        assertEquals(SessionStatus.IDLE, converters.sessionStatus("FUTURE_STATUS"))
        assertEquals(WarningStage.NONE, converters.warningStage("BROKEN"))
        assertNull(converters.consoleType("UNKNOWN_CONSOLE"))
        assertNull(converters.paymentMethod("UNKNOWN_PAYMENT"))
    }
}
