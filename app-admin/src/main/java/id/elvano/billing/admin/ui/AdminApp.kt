package id.elvano.billing.admin.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.elvano.billing.admin.data.PairingStore
import id.elvano.billing.admin.data.TransactionDatabase
import id.elvano.billing.admin.data.TransactionEntity
import androidx.room.Room
import id.elvano.billing.admin.network.AdminDiscovery
import id.elvano.billing.admin.network.UnitWsClient
import id.elvano.billing.admin.security.PinAuthStore
import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private val unitIds = (1..6).map { "UNIT-%02d".format(it) }

@Composable
fun AdminApp(context: Context) {
    val scope = rememberCoroutineScope()
    val auth = remember { PinAuthStore(context) }
    val pairing = remember { PairingStore(context) }
    val database = remember { Room.databaseBuilder(context, TransactionDatabase::class.java, "elvano_transactions.db").build() }
    var ready by remember { mutableStateOf(false) }
    var loggedIn by remember { mutableStateOf(false) }
    var createPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var pairingOpen by remember { mutableStateOf(false) }
    val clients = remember { mutableStateMapOf<String, UnitWsClient>() }
    val addresses = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(Unit) { createPin = !auth.hasPin(); ready = true }
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF2F4F7)) {
            if (!ready) Text("Memuat…")
            else if (!loggedIn) Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (createPin) "BUAT PIN KASIR" else "LOGIN KASIR", fontSize = 26.sp)
                Text("PIN 4–6 digit")
                OutlinedTextField(pin, { if (it.length <= 6 && it.all(Char::isDigit)) pin = it }, label = { Text("PIN") })
                Button(onClick = {
                    scope.launch {
                        if (createPin) {
                            if (pin.length in 4..6) { auth.setPin(pin); loggedIn = true; createPin = false } else feedback = "PIN harus 4–6 digit"
                        } else when (val result = auth.verify(pin)) {
                            PinAuthStore.Result.Accepted -> loggedIn = true
                            PinAuthStore.Result.Invalid -> feedback = "PIN salah"
                            PinAuthStore.Result.NotConfigured -> { createPin = true; feedback = "Buat PIN kasir" }
                            is PinAuthStore.Result.Blocked -> feedback = "Terkunci " + result.seconds + " detik"
                        }
                        pin = ""
                    }
                }) { Text(if (createPin) "Simpan PIN & masuk" else "Masuk") }
                Text(feedback, color = Color.Red)
            } else Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("ELVANO STATION", fontSize = 22.sp); Text("Dashboard kasir • 6 unit", color = Color.Gray) }
                    Button(onClick = { pairingOpen = true }) { Text("Pairing") }
                }
                LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(unitIds) { unit -> UnitCard(unit, clients[unit], addresses[unit], database) }
                }
                if (pairingOpen) PairingDialog(context, pairing, clients, addresses) { pairingOpen = false }
            }
        }
    }
}

@Composable
private fun UnitCard(unit: String, client: UnitWsClient?, address: String?, database: TransactionDatabase) {
    val scope = rememberCoroutineScope()
    val status by (client?.status ?: remember { kotlinx.coroutines.flow.MutableStateFlow(UnitWsClient.Status.DISCONNECTED) }).collectAsState()
    val snapshot by (client?.snapshot ?: remember { kotlinx.coroutines.flow.MutableStateFlow<SessionSnapshot?>(null) }).collectAsState()
    var controls by remember { mutableStateOf(false) }
    var minutes by remember { mutableStateOf("30") }
    var result by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.UNPAID) }
    var baseRemaining by remember { mutableStateOf(0L) }
    var baseAt by remember { mutableStateOf(0L) }
    var displayRemaining by remember { mutableStateOf(0L) }
    LaunchedEffect(snapshot?.revision) {
        snapshot?.let { baseRemaining = it.remainingMs; baseAt = SystemClock.elapsedRealtime(); displayRemaining = it.remainingMs }
    }
    LaunchedEffect(snapshot?.status) {
        while (true) {
            val running = snapshot?.status == SessionStatus.RUNNING || snapshot?.status == SessionStatus.WARNING
            displayRemaining = if (running) (baseRemaining - (SystemClock.elapsedRealtime() - baseAt)).coerceAtLeast(0L) else baseRemaining
            withFrameNanos { }
        }
    }
    fun send(payload: CommandPayload) {
        scope.launch {
            val accepted = client?.sendCommand(payload) == true
            result = if (accepted) "STATE ACK diterima" else "Menunggu ACK / timeout"
            if (accepted) {
                val eventType = when (payload) {
                    is CommandPayload.Start -> "START"
                    is CommandPayload.Extend -> "EXTEND"
                    is CommandPayload.Reduce -> "REDUCE"
                    is CommandPayload.Stop -> "STOP"
                    is CommandPayload.Pause -> "PAUSE"
                    is CommandPayload.Resume -> "RESUME"
                    is CommandPayload.ResetToIdle -> "RESET_TO_IDLE"
                    is CommandPayload.ConfirmRecovery -> "CONFIRM_RECOVERY"
                }
                database.transactions().append(TransactionEntity(
                    UUID.randomUUID().toString(), unit,
                    snapshot?.revision?.toString() ?: UUID.randomUUID().toString(), null,
                    eventType, System.currentTimeMillis(), 0L, method.name, payload.toString()
                ))
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color.LightGray)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(unit, fontSize = 18.sp); Text(status.name, fontSize = 10.sp, color = if (status == UnitWsClient.Status.CONNECTED) Color(0xFF16834A) else Color.Gray)
            }
            Text(address ?: "Belum pairing", color = Color.Gray, fontSize = 11.sp)
            Text(snapshot?.let { timeText(displayRemaining) } ?: "—:—:—", fontSize = 27.sp)
            Text(snapshot?.status?.name ?: "IDLE", fontSize = 11.sp)
            OutlinedButton(onClick = { controls = !controls }) { Text(if (controls) "Tutup kontrol" else "Kontrol sesi") }
            if (controls) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.FIXED, ConsoleType.PS4, 60)) }) { Text("1j") }
                    Button(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.FIXED, ConsoleType.PS4, 120)) }) { Text("2j") }
                    Button(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.FIXED, ConsoleType.PS4, 180)) }) { Text("3j") }
                    OutlinedButton(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.OPEN, ConsoleType.PS4)) }) { Text("Open 6j") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { send(CommandPayload.Pause(UUID.randomUUID().toString())) }) { Text("Pause") }
                    OutlinedButton(onClick = { send(CommandPayload.Resume(UUID.randomUUID().toString())) }) { Text("Resume") }
                    OutlinedButton(onClick = { send(CommandPayload.Stop(UUID.randomUUID().toString())) }) { Text("Stop") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = { Text("Menit") }, modifier = Modifier.width(90.dp))
                    OutlinedButton(onClick = { minutes.toIntOrNull()?.let { send(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.FIXED, ConsoleType.PS4, it)) } }) { Text("Custom Start") }
                    OutlinedButton(onClick = { send(CommandPayload.Extend(UUID.randomUUID().toString(), 30)) }) { Text("+30") }
                    OutlinedButton(onClick = { send(CommandPayload.Extend(UUID.randomUUID().toString(), 60)) }) { Text("+60") }
                    OutlinedButton(onClick = { minutes.toIntOrNull()?.let { send(CommandPayload.Extend(UUID.randomUUID().toString(), it)) } }) { Text("+Custom") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { minutes.toIntOrNull()?.let { send(CommandPayload.Reduce(UUID.randomUUID().toString(), it)) } }) { Text("Reduce") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            val reset = client?.sendCommand(CommandPayload.ResetToIdle(UUID.randomUUID().toString())) == true
                            result = if (reset && client?.sendCommand(CommandPayload.Start(UUID.randomUUID().toString(), unit, BillingMode.FIXED, ConsoleType.PS4, 60)) == true) "Lanjut Main berhasil; parent dicatat lokal" else "Lanjut Main gagal"
                        }
                    }) { Text("Lanjut Main") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    PaymentMethod.entries.forEach { payment -> TextButton(onClick = { method = payment }) { Text(payment.name, fontSize = 9.sp) } }
                }
                Text("Pembayaran: " + method.name, fontSize = 10.sp)
                Text(result, fontSize = 10.sp, color = Color(0xFF315D9A))
            }
        }
    }
}

@Composable
private fun PairingDialog(context: Context, store: PairingStore, clients: MutableMap<String, UnitWsClient>, addresses: MutableMap<String, String>, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    var unit by remember { mutableStateOf("UNIT-01") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var pin by remember { mutableStateOf("0000") }
    var json by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Scan NSD, parse JSON QR, atau IP manual.") }
    val discovery = remember { id.elvano.billing.admin.network.AdminDiscovery(context) }
    AlertDialog(onDismissRequest = { discovery.stop(); close() }, title = { Text("Pairing unit") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(message, fontSize = 12.sp)
            Button(onClick = {
                discovery.start({ found -> scope.launch { unit = found.unitId ?: unit; host = found.host; port = found.port.toString(); message = "Ditemukan " + found.name } }, { message = "NSD error " + it })
                message = "Mencari _elvano._tcp."
            }) { Text("Scan NSD") }
            OutlinedTextField(json, { json = it }, label = { Text("JSON QR pairing") })
            OutlinedButton(onClick = {
                runCatching {
                    val obj = org.json.JSONObject(json)
                    unit = obj.getString("unitId"); host = obj.getString("host"); port = obj.optInt("port", 8080).toString()
                    message = "JSON QR berhasil dibaca"
                }.onFailure { message = "Format JSON tidak valid" }
            }) { Text("Parse JSON QR") }
            OutlinedTextField(unit, { unit = it }, label = { Text("Unit ID") })
            OutlinedTextField(host, { host = it }, label = { Text("IP private LAN") })
            OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") })
            OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("PIN unit") })
            Button(onClick = {
                scope.launch {
                    runCatching {
                        val c = UnitWsClient(unit, host, port.toInt(), { pin })
                        store.save(unit, host, port.toInt()); clients[unit] = c; addresses[unit] = host + ":" + port
                        c.connect(); message = "Tersimpan. Menunggu STATE_SNAPSHOT untuk ACK koneksi."
                    }.onFailure { message = it.message ?: "Pairing gagal" }
                }
            }) { Text("Simpan & tes koneksi") }
        }
    }, confirmButton = { TextButton(onClick = { discovery.stop(); close() }) { Text("Selesai") } })
}

private fun timeText(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d:%02d".format(seconds / 3600L, seconds % 3600L / 60L, seconds % 60L)
}
