package id.elvano.billing.tv.network

import android.os.SystemClock
import id.elvano.billing.core.network.HmacAuthHelper
import id.elvano.billing.core.network.LocalSubnetValidator
import id.elvano.billing.protocol.ProtocolConfig
import id.elvano.billing.protocol.engine.CommandResult
import id.elvano.billing.protocol.engine.SessionEffect
import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.SessionSnapshot
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.net.InetAddress

class TvWebSocketServer(
    private val machine: SessionStateMachine,
    private val pinProvider: () -> String,
    private val onStateChanged: suspend (id.elvano.billing.protocol.model.SessionState) -> Unit,
    private val onHdmiSwitchRequested: suspend (String?, ConsoleType) -> Unit = { _, _ -> }
) {
    private val writer = Mutex()
    private val mutableSnapshot = MutableStateFlow(machine.state.toSnapshot(SystemClock.elapsedRealtime()))
    val stateSnapshot: StateFlow<SessionSnapshot> = mutableSnapshot.asStateFlow()

    suspend fun refreshNow() = writer.withLock {
        val state = machine.refresh(SystemClock.elapsedRealtime())
        mutableSnapshot.value = state.toSnapshot(SystemClock.elapsedRealtime())
        onStateChanged(state)
    }

    fun start() = embeddedServer(CIO, host = "0.0.0.0", port = ProtocolConfig.DEFAULT_PORT) {
        install(WebSockets)
        routing {
            webSocket(ProtocolConfig.WEBSOCKET_PATH) {
                val remote = call.request.local.remoteHost
                val address = runCatching { InetAddress.getByName(remote) }.getOrNull()
                if (address == null || !LocalSubnetValidator.isAllowed(address)) {
                    close()
                    return@webSocket
                }
                val nonce = HmacAuthHelper.createNonce()
                send(ProtocolConfig.json.encodeToString(WsMessage.AuthChallenge(nonce, ProtocolConfig.VERSION)))
                var authenticated = false
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val message = runCatching { ProtocolConfig.json.decodeFromString<WsMessage>(frame.readText()) }.getOrNull() ?: continue
                    when (message) {
                        is WsMessage.AuthResponse -> {
                            val accepted = message.nonce == nonce && HmacAuthHelper.verify(pinProvider(), nonce, message.pin)
                            authenticated = accepted
                            send(ProtocolConfig.json.encodeToString(WsMessage.AuthResult(accepted, if (accepted) "LAN-" + nonce.take(12) else null)))
                            if (accepted) send(ProtocolConfig.json.encodeToString(WsMessage.StateSnapshot(stateSnapshot.value)))
                        }
                        is WsMessage.SyncRequest -> if (authenticated) send(ProtocolConfig.json.encodeToString(WsMessage.StateSnapshot(stateSnapshot.value)))
                        is WsMessage.Command -> if (authenticated) {
                            val result = writer.withLock {
                                val executed = machine.execute(message.payload, SystemClock.elapsedRealtime())
                                if (executed is CommandResult.Accepted) {
                                    mutableSnapshot.value = executed.state.toSnapshot(SystemClock.elapsedRealtime())
                                    onStateChanged(executed.state)
                                }
                                executed
                            }
                            if (result is CommandResult.Accepted) {
                                result.effects.filterIsInstance<SessionEffect.SwitchHdmiInput>().forEach { effect ->
                                    runCatching { onHdmiSwitchRequested(result.state.sessionId, effect.consoleType) }
                                }
                            }
                            when (result) {
                                is CommandResult.Accepted -> send(ProtocolConfig.json.encodeToString(WsMessage.StateSnapshot(result.state.toSnapshot(SystemClock.elapsedRealtime()))))
                                is CommandResult.Rejected -> send(ProtocolConfig.json.encodeToString(WsMessage.Error(result.code, result.message)))
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }.start(wait = false)
}
