package id.elvano.billing.tv.service

import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.protocol.model.SessionSnapshot
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.hdmi.HdmiSwitchCoordinator
import id.elvano.billing.tv.local.RoomTvStateCheckpointStore
import id.elvano.billing.tv.network.TvWebSocketServer
import io.ktor.server.engine.EmbeddedServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TvSessionController(
    private val configStore: TvConfigStore,
    private val checkpointStore: RoomTvStateCheckpointStore,
    private val hdmiCoordinator: HdmiSwitchCoordinator
) {
    private val mutex = Mutex()
    private val mutableSnapshot = MutableStateFlow(
        SessionStateMachine("UNIT-01").state.toSnapshot(android.os.SystemClock.elapsedRealtime())
    )
    val snapshot: StateFlow<SessionSnapshot> = mutableSnapshot.asStateFlow()
    private var machine: SessionStateMachine? = null
    private var server: TvWebSocketServer? = null
    private var engine: EmbeddedServer<*, *>? = null

    suspend fun startServer() = mutex.withLock {
        if (server != null) return@withLock
        val config = configStore.get()
        val stateMachine = SessionStateMachine(config.unitId)
        val saved = checkpointStore.load(config.unitId)
        if (saved != null) stateMachine.restoreCheckpoint(saved)
        machine = stateMachine
        mutableSnapshot.value = stateMachine.state.toSnapshot(android.os.SystemClock.elapsedRealtime())
        val instance = TvWebSocketServer(
            stateMachine,
            { config.deviceSecret },
            { state ->
                checkpointStore.save(state)
                if (state.finalized) checkpointStore.archiveFinalizedSession(state)
                if (state.status == SessionStatus.IDLE) hdmiCoordinator.onSessionReturnedToIdle()
                mutableSnapshot.value = state.toSnapshot(android.os.SystemClock.elapsedRealtime())
            },
            { sessionId, _ ->
                val currentConfig = configStore.get()
                hdmiCoordinator.onStartSessionEvent(
                    sessionId,
                    currentConfig.autoSwitchHdmiEnabled,
                    currentConfig.selectedHdmiInputId,
                    currentConfig.fallbackLiveTvPackage
                )
            }
        )
        server = instance
        engine = instance.start()
    }

    suspend fun refreshNow() {
        val current = server ?: return
        current.refreshNow()
        mutableSnapshot.value = current.stateSnapshot.value
    }

    suspend fun stopServer() = mutex.withLock {
        engine?.stop(500L, 1_000L)
        engine = null
        server = null
        machine = null
    }
}
