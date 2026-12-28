package id.elvano.billing.admin.network

import id.elvano.billing.admin.local.AdminLedgerRepository
import id.elvano.billing.admin.local.AdminPrefsStore
import id.elvano.billing.admin.local.dao.PairedUnitDao
import id.elvano.billing.admin.local.entity.PairedUnitEntity
import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.SessionSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class UnitRuntimeState(
    val config: PairedUnitConfig? = null,
    val status: UnitWsClient.Status = UnitWsClient.Status.DISCONNECTED,
    val snapshot: SessionSnapshot? = null,
    val pendingCommand: String? = null,
    val feedback: String = ""
)

enum class CommandSendResult { ACKNOWLEDGED, REJECTED, TIMEOUT, NOT_CONNECTED }

class AdminConnectionManager(
    private val pairedUnitDao: PairedUnitDao,
    private val prefsStore: AdminPrefsStore,
    private val ledgerRepository: AdminLedgerRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val mutableUnits = MutableStateFlow((1..6).associate { "UNIT-%02d".format(it) to UnitRuntimeState() })
    val units: StateFlow<Map<String, UnitRuntimeState>> = mutableUnits.asStateFlow()
    private val clients = mutableMapOf<String, UnitWsClient>()
    private val observers = mutableMapOf<String, Job>()
    private var started = false

    @Synchronized
    fun start() {
        if (started) return
        started = true
        scope.launch {
            pairedUnitDao.observeAll().collect { rows -> synchronize(rows) }
        }
    }

    suspend fun pair(config: PairedUnitConfig) {
        require(config.unitId.matches(Regex("UNIT-0[1-6]")))
        require(config.port in 1..65535)
        require(config.deviceSecret.matches(Regex("[0-9a-fA-F]{64}")))
        pairedUnitDao.upsert(PairedUnitEntity.from(config))
    }

    suspend fun remove(unitId: String) {
        clients.remove(unitId)?.disconnect()
        observers.remove(unitId)?.cancel()
        pairedUnitDao.deleteById(unitId)
        mutableUnits.value = mutableUnits.value + (unitId to UnitRuntimeState())
    }

    suspend fun send(unitId: String, payload: CommandPayload): CommandSendResult {
        val client = clients[unitId] ?: return CommandSendResult.NOT_CONNECTED
        val before = mutableUnits.value[unitId]
        if (before?.pendingCommand != null) return CommandSendResult.TIMEOUT
        mutableUnits.value = mutableUnits.value + (unitId to (before ?: UnitRuntimeState()).copy(pendingCommand = payload.commandId, feedback = "Menunggu konfirmasi TV..."))
        return try {
            if (client.status.value != UnitWsClient.Status.CONNECTED) CommandSendResult.NOT_CONNECTED
            else if (client.sendCommand(payload)) CommandSendResult.ACKNOWLEDGED else CommandSendResult.TIMEOUT
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            CommandSendResult.REJECTED
        } finally {
            val current = mutableUnits.value[unitId] ?: UnitRuntimeState()
            mutableUnits.value = mutableUnits.value + (unitId to current.copy(pendingCommand = null,
                feedback = when (client.status.value) {
                    UnitWsClient.Status.CONNECTED -> if (current.snapshot?.revision != before?.snapshot?.revision) "Konfirmasi TV diterima" else "Menunggu ACK / timeout"
                    else -> "TV tidak terhubung"
                }))
        }
    }

    suspend fun testConnection(config: PairedUnitConfig): Boolean {
        val temporary = UnitWsClient(config.unitId, config.ip, config.port, { config.deviceSecret })
        return try {
            temporary.connect()
            withTimeoutOrNull(10_000L) {
                while (temporary.status.value != UnitWsClient.Status.CONNECTED) delay(100L)
                true
            } ?: false
        } finally {
            temporary.disconnect()
        }
    }

    @Synchronized
    private fun synchronize(rows: List<PairedUnitEntity>) {
        val configs = rows.associate { it.unitId to it.toConfig() }
        clients.keys.filter { it !in configs }.forEach { key ->
            clients.remove(key)?.disconnect()
            observers.remove(key)?.cancel()
        }
        configs.forEach { (unitId, config) ->
            if (clients[unitId] == null) {
                val client = UnitWsClient(unitId, config.ip, config.port, { config.deviceSecret })
                clients[unitId] = client
                mutableUnits.value = mutableUnits.value + (unitId to UnitRuntimeState(config = config))
                client.connect()
                observers[unitId] = scope.launch {
                    launch {
                        client.status.collect { status ->
                            val old = mutableUnits.value[unitId] ?: UnitRuntimeState()
                            mutableUnits.value = mutableUnits.value + (unitId to old.copy(config = config, status = status))
                        }
                    }
                    client.snapshot.distinctUntilChanged().collect { snapshot ->
                        val old = mutableUnits.value[unitId] ?: UnitRuntimeState()
                        mutableUnits.value = mutableUnits.value + (unitId to old.copy(config = config, snapshot = snapshot))
                        if (snapshot?.finalized == true) {
                            val prefs = prefsStore.read()
                            ledgerRepository.archiveFinalizedSnapshot(WsMessage.StateSnapshot(snapshot), prefs.adminClientId, System.currentTimeMillis())
                        }
                    }
                }
            }
        }
    }

    fun client(unitId: String): UnitWsClient? = clients[unitId]
}
