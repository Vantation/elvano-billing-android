package id.elvano.billing.admin.network

import android.os.SystemClock
import id.elvano.billing.core.network.ExponentialBackoffPolicy
import id.elvano.billing.core.network.HmacAuthHelper
import id.elvano.billing.core.network.LocalSubnetValidator
import id.elvano.billing.protocol.ProtocolConfig
import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.SessionSnapshot
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

class UnitWsClient(
    val unitId: String,
    private val host: String,
    private val port: Int = 8080,
    private val pinProvider: suspend () -> String,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    enum class Status { DISCONNECTED, CONNECTING, AUTHENTICATING, WAITING_ACK, CONNECTED, ERROR }

    private val statusState = MutableStateFlow(Status.DISCONNECTED)
    val status: StateFlow<Status> = statusState.asStateFlow()
    private val snapshotState = MutableStateFlow<SessionSnapshot?>(null)
    val snapshot: StateFlow<SessionSnapshot?> = snapshotState.asStateFlow()
    private val client = HttpClient(OkHttp) { install(WebSockets) }
    private val backoff = ExponentialBackoffPolicy()
    private val nonceCounter = AtomicLong()
    private var job: Job? = null
    private var sender: (suspend (String) -> Unit)? = null
    private var lastPong = 0L
    private var revisionAtCommand = -1L

    fun connect() {
        if (job?.isActive == true) return
        job = scope.launch {
            var attempt = 0
            while (isActive) {
                statusState.value = Status.CONNECTING
                try {
                    require(LocalSubnetValidator.isAllowed(host)) { "IP harus private LAN" }
                    client.webSocket(host = host, port = port, path = ProtocolConfig.WEBSOCKET_PATH) {
                        sender = { send(Frame.Text(it)) }
                        val first = withTimeoutOrNull(5_000L) { incoming.receive() } ?: error("Challenge timeout")
                        require(first is Frame.Text)
                        val challenge = ProtocolConfig.json.decodeFromString<WsMessage>(first.readText()) as WsMessage.AuthChallenge
                        statusState.value = Status.AUTHENTICATING
                        val proof = HmacAuthHelper.sign(pinProvider(), challenge.nonce)
                        send(Frame.Text(ProtocolConfig.json.encodeToString(WsMessage.AuthResponse(proof, challenge.nonce))))
                        val authFrame = withTimeoutOrNull(5_000L) { incoming.receive() } ?: error("Auth timeout")
                        require(authFrame is Frame.Text)
                        require((ProtocolConfig.json.decodeFromString<WsMessage>(authFrame.readText()) as WsMessage.AuthResult).accepted) { "PIN unit ditolak" }
                        send(Frame.Text(ProtocolConfig.json.encodeToString(WsMessage.SyncRequest())))
                        statusState.value = Status.WAITING_ACK
                        lastPong = SystemClock.elapsedRealtime()
                        val heartbeat = launch {
                            while (isActive) {
                                delay(4_000L)
                                send(Frame.Text(ProtocolConfig.json.encodeToString(WsMessage.HeartbeatPing(nonceCounter.incrementAndGet(), SystemClock.elapsedRealtime()))))
                                if (SystemClock.elapsedRealtime() - lastPong > 12_000L) error("Heartbeat timeout")
                            }
                        }
                        try {
                            for (frame in incoming) {
                                if (frame is Frame.Pong) {
                                    lastPong = SystemClock.elapsedRealtime()
                                    continue
                                }
                                if (frame !is Frame.Text) continue
                                when (val message = ProtocolConfig.json.decodeFromString<WsMessage>(frame.readText())) {
                                    is WsMessage.StateSnapshot -> {
                                        snapshotState.value = message.snapshot
                                        statusState.value = Status.CONNECTED
                                    }
                                    is WsMessage.HeartbeatPong -> lastPong = SystemClock.elapsedRealtime()
                                    is WsMessage.Error, is WsMessage.CommandRejected -> statusState.value = Status.ERROR
                                    else -> Unit
                                }
                            }
                        } finally {
                            heartbeat.cancel()
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    statusState.value = Status.DISCONNECTED
                    sender = null
                }
                delay(backoff.delayForAttempt(attempt++))
            }
        }
    }

    suspend fun sendCommand(payload: CommandPayload): Boolean {
        revisionAtCommand = snapshotState.value?.revision ?: -1L
        statusState.value = Status.WAITING_ACK
        val send = sender ?: return false
        send(Frame.Text(ProtocolConfig.json.encodeToString(WsMessage.Command(payload))))
        return withTimeoutOrNull(12_000L) {
            snapshotState.first { it != null && it.revision > revisionAtCommand }
            true
        } ?: false
    }

    fun disconnect() {
        job?.cancel()
        job = null
        sender = null
        statusState.value = Status.DISCONNECTED
        client.close()
    }
}
