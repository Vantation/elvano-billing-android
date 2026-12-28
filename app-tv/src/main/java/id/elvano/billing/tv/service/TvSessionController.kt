package id.elvano.billing.tv.service

import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.protocol.model.SessionSnapshot
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.local.RoomTvStateCheckpointStore
import id.elvano.billing.tv.network.TvWebSocketServer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TvSessionController(
    private val configStore: TvConfigStore,
    private val checkpointStore: RoomTvStateCheckpointStore
) {
    private val mutex = Mutex()
    private val mutableSnapshot = MutableStateFlow(SessionStateMachine("UNIT-01").state.toSnapshot(android.os.SystemClock.elapsedRealtime()))
    val snapshot: StateFlow<SessionSnapshot> = mutableSnapshot.asStateFlow()
    private var machine: SessionStateMachine? = null
    private var server: TvWebSocketServer? = null

    suspend fun startServer() = mutex.withLock {
        if (server != null) return@withLock
        val config = configStore.get()
        val stateMachine = SessionStateMachine(config.unitId)
        val saved = checkpointStore.load(config.unitId)
        if (saved != null) stateMachine.restoreCheckpoint(saved)
        machine = stateMachine
        mutableSnapshot.value = stateMachine.state.toSnapshot(android.os.SystemClock.elapsedRealtime())
        val instance = TvWebSocketServer(stateMachine, { config.deviceSecret }) { state ->
            checkpointStore.save(state)
            if (state.finalized) checkpointStore.archiveFinalizedSession(state)
            mutableSnapshot.value = state.toSnapshot(android.os.SystemClock.elapsedRealtime())
        }
        server = instance
        instance.start()
        Unit
    }

    suspend fun refreshNow() {
        val current = server ?: return
        current.refreshNow()
        mutableSnapshot.value = current.stateSnapshot.value
    }

    suspend fun stopServer() = mutex.withLock {
        server?.refreshNow()
        server = null
        machine = null
    }
}
