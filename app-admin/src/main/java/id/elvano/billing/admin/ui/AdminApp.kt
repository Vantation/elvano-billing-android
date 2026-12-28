package id.elvano.billing.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.elvano.billing.admin.local.AdminLedgerRepository
import id.elvano.billing.admin.local.AdminPrefsStore
import id.elvano.billing.admin.local.LedgerAggregator
import id.elvano.billing.admin.network.AdminConnectionManager
import id.elvano.billing.admin.network.CommandSendResult
import id.elvano.billing.admin.network.PairedUnitConfig
import id.elvano.billing.admin.network.UnitRuntimeState
import id.elvano.billing.admin.network.UnitWsClient
import id.elvano.billing.admin.security.PinHasher
import id.elvano.billing.admin.ui.pairing.CameraQrPreview
import id.elvano.billing.core.network.PairingPayloadCodec
import id.elvano.billing.core.network.NsdDiscoveryClient
import id.elvano.billing.core.ui.format.formatCountdown
import id.elvano.billing.core.ui.format.formatEpochTime
import id.elvano.billing.core.ui.format.formatRupiah
import id.elvano.billing.core.ui.format.paymentLabel
import id.elvano.billing.core.ui.format.statusLabel
import id.elvano.billing.core.ui.theme.ElvanoColors
import id.elvano.billing.core.ui.theme.statusColor
import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.model.BillingMode
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.PaymentMethod
import id.elvano.billing.protocol.model.SessionEndReason
import id.elvano.billing.protocol.model.SessionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinInject
import java.util.UUID

@Composable
fun AdminApp() {
    val nav = rememberNavController()
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF22D3EE), background = Color(0xFF0B0F17), surface = Color(0xFF131A26))) {
        NavHost(navController = nav, startDestination = "pin") {
            composable("pin") { PinScreen { nav.navigate("dashboard") { popUpTo("pin") { inclusive = true } } } }
            composable("dashboard") { DashboardScreen(
                onUnit = { nav.navigate("unit_detail/" + it) },
                onPair = { nav.navigate("pairing") }, onHistory = { nav.navigate("history") }, onSettings = { nav.navigate("settings") }
            ) }
            composable("unit_detail/{unitId}", arguments = listOf(navArgument("unitId") { type = NavType.StringType })) {
                UnitDetailScreen(requireNotNull(it.arguments?.getString("unitId")), onBack = { nav.popBackStack() })
            }
            composable("pairing") { PairingScreen(onBack = { nav.popBackStack() }) }
            composable("history") { HistoryScreen(onBack = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

@Composable
private fun PinScreen(onSuccess: () -> Unit) {
    val prefsStore: AdminPrefsStore = koinInject()
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var attempts by remember { mutableIntStateOf(0) }
    var lockoutUntil by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val p = prefsStore.read()
        creating = p.pinHashHex.isBlank()
        attempts = p.pinFailedAttempts
        lockoutUntil = p.pinLockoutUntilEpochMs
        loaded = true
    }
    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(lockoutUntil) {
        while (lockoutUntil > System.currentTimeMillis()) {
            seconds = (lockoutUntil - System.currentTimeMillis() + 999L) / 1000L
            delay(1_000L)
        }
        seconds = 0L
    }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("ELVANO STATION", color = Color(0xFF22D3EE), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(if (creating) "Buat PIN Kasir (4–6 digit)" else "Login Kasir", color = Color.White, fontSize = 28.sp)
        Text("PIN", color = Color.LightGray)
        OutlinedTextField(pin, { if (it.length <= 6 && it.all(Char::isDigit)) pin = it }, label = { Text("Masukkan PIN") }, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, textAlign = TextAlign.Start))
        if (creating) OutlinedTextField(confirmation, { if (it.length <= 6 && it.all(Char::isDigit)) confirmation = it }, label = { Text("Konfirmasi PIN") }, modifier = Modifier.fillMaxWidth())
        Column {
            (1..3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { col ->
                        val digit = (row - 1) * 3 + col
                        Button(onClick = { if (pin.length < 6) pin += digit.toString() }, modifier = Modifier.weight(1f)) { Text(digit.toString(), fontSize = 24.sp) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pin = pin.dropLast(1) }, modifier = Modifier.weight(1f)) { Text("Hapus") }
                Button(onClick = { if (pin.length < 6) pin += "0" }, modifier = Modifier.weight(1f)) { Text("0", fontSize = 24.sp) }
                OutlinedButton(onClick = { pin = ""; confirmation = "" }, modifier = Modifier.weight(1f)) { Text("Reset") }
            }
        }
        Button(enabled = loaded && seconds == 0L, onClick = {
            scope.launch {
                val prefs = prefsStore.read()
                if (creating) {
                    if (!AdminInputValidation.validPinConfirmation(pin, confirmation)) message = "PIN harus 4–6 digit dan konfirmasi harus sama."
                    else {
                        val hashed = PinHasher.hash(pin)
                        prefsStore.write(prefs.copy(pinSaltHex = hashed.saltHex, pinHashHex = hashed.hashHex, pinFailedAttempts = 0, pinLockoutUntilEpochMs = 0L))
                        onSuccess()
                    }
                } else if (PinHasher.verify(pin, prefs.pinSaltHex, prefs.pinHashHex)) {
                    prefsStore.write(prefs.copy(pinFailedAttempts = 0, pinLockoutUntilEpochMs = 0L))
                    onSuccess()
                } else {
                    val failed = prefs.pinFailedAttempts + 1
                    val until = if (failed >= 5) System.currentTimeMillis() + 60_000L else 0L
                    prefsStore.write(prefs.copy(pinFailedAttempts = if (until > 0L) 0 else failed, pinLockoutUntilEpochMs = until))
                    lockoutUntil = until
                    message = if (until > 0L) "Terlalu banyak percobaan. Terkunci 60 detik." else "PIN salah."
                }
                pin = ""; confirmation = ""
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(if (creating) "Simpan PIN & Masuk" else "Masuk") }
        Text(if (seconds > 0L) "Coba lagi dalam " + seconds + " detik" else message, color = Color(0xFFFF8A80), textAlign = TextAlign.Start)
    }
}

@Composable
private fun DashboardScreen(onUnit: (String) -> Unit, onPair: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    val manager: AdminConnectionManager = koinInject()
    val units by manager.units.collectAsState()
    LaunchedEffect(Unit) { manager.start() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000L); now = System.currentTimeMillis() } }
    val active = units.values.count { unit -> unit.snapshot?.status == SessionStatus.RUNNING || unit.snapshot?.status == SessionStatus.WARNING || unit.snapshot?.status == SessionStatus.PAUSED }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("ELVANO STATION", color = Color(0xFF22D3EE), fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("Dashboard kasir • 6 unit", color = Color.LightGray) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onPair) { Text("Pairing") }
                TextButton(onClick = onHistory) { Text("Riwayat") }
                TextButton(onClick = onSettings) { Text("Pengaturan") }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Unit aktif", active.toString(), Modifier.weight(1f))
            SummaryCard("Unit terpasang", units.values.count { it.config != null }.toString(), Modifier.weight(1f))
        }
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items((1..6).map { "UNIT-%02d".format(it) }) { id -> UnitCard(id, units[id] ?: UnitRuntimeState(), now, onUnit, onPair) }
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2536))) {
        Column(Modifier.padding(12.dp)) { Text(title, color = Color.LightGray); Text(value, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun UnitCard(id: String, unit: UnitRuntimeState, now: Long, onUnit: (String) -> Unit, onPair: () -> Unit) {
    val snap = unit.snapshot
    var menu by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF131A26)), border = BorderStroke(1.dp, Color(0xFF2B374D))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(id, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Box {
                    TextButton(onClick = { menu = true }) { Text("⋮") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Tes koneksi") }, onClick = { menu = false; unit.config?.let { } })
                        DropdownMenuItem(text = { Text("Ubah IP / Pairing") }, onClick = { menu = false; onPair() })
                    }
                }
            }
            Text(unit.config?.unitName ?: "Belum dipasangkan", color = Color.LightGray)
            Text(if (unit.status == UnitWsClient.Status.CONNECTED) "Terhubung" else "Terputus", color = if (unit.status == UnitWsClient.Status.CONNECTED) Color(0xFF22C55E) else Color.Gray)
            Text(snap?.let { statusLabel(it.status) } ?: "Belum ada snapshot", color = snap?.let { statusColor(it.status) } ?: Color.Gray, fontWeight = FontWeight.Bold)
            Text(snap?.let { formatCountdown(if (it.status == SessionStatus.RUNNING || it.status == SessionStatus.WARNING) it.remainingMs else it.remainingMs) } ?: "--:--:--", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(snap?.packageName ?: "—", color = Color.LightGray)
            Text(formatRupiah(snap?.totalPriceIdr ?: 0L), color = Color(0xFF22D3EE))
            if (unit.pendingCommand != null) Text("Menunggu konfirmasi TV...", color = Color(0xFFF59E0B))
            else Text(unit.feedback, color = Color.LightGray, fontSize = 11.sp)
            Button(onClick = { if (unit.config == null) onPair() else onUnit(id) }, modifier = Modifier.fillMaxWidth()) { Text(if (unit.config == null) "Pairing Unit" else "Detail") }
        }
    }
}

@Composable
private fun UnitDetailScreen(unitId: String, onBack: () -> Unit) {
    val manager: AdminConnectionManager = koinInject()
    val ledger: AdminLedgerRepository = koinInject()
    val prefs: AdminPrefsStore = koinInject()
    val units by manager.units.collectAsState()
    val unit = units[unitId] ?: UnitRuntimeState()
    val snap = unit.snapshot
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("30") }
    var method by remember { mutableStateOf(PaymentMethod.UNPAID) }
    var openLimit by remember { mutableIntStateOf(360) }
    var rate by remember { mutableLongStateOf(5_000L) }
    LaunchedEffect(unitId) { val p = prefs.read(); openLimit = p.defaultOpenBillingMaxMinutes; rate = if (unit.config?.consoleType == ConsoleType.PS3) p.defaultHourlyRatePs3Idr else p.defaultHourlyRatePs4Idr }
    fun send(payload: CommandPayload) {
        scope.launch {
            message = "Menunggu konfirmasi TV..."
            message = when (manager.send(unitId, payload)) {
                CommandSendResult.ACKNOWLEDGED -> "Konfirmasi TV diterima."
                CommandSendResult.REJECTED -> "Perintah ditolak TV."
                CommandSendResult.TIMEOUT -> "Timeout: snapshot ACK tidak diterima."
                CommandSendResult.NOT_CONNECTED -> "TV tidak terhubung ke LAN."
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(unitId, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold); TextButton(onClick = onBack) { Text("Kembali") } }
        Text(unit.config?.unitName ?: "Belum pairing", color = Color.LightGray)
        Text(snap?.let { statusLabel(it.status) } ?: "Belum terhubung", color = snap?.let { statusColor(it.status) } ?: Color.Gray)
        Text(snap?.let { formatCountdown(it.remainingMs) } ?: "--:--:--", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold)
        Text(formatRupiah(snap?.totalPriceIdr ?: 0L), color = Color(0xFF22D3EE), fontSize = 22.sp)
        if (snap == null || snap.status == SessionStatus.IDLE) {
            Text("Mulai Sesi", color = Color.White, fontSize = 20.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 120, 180).forEach { duration ->
                    Button(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unitId, BillingMode.FIXED, unit.config?.consoleType ?: ConsoleType.PS3, duration)) }) { Text(duration.toString() + "m") }
                }
            }
            OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = { Text("Custom durasi menit") })
            Button(onClick = { minutes.toIntOrNull()?.let { send(CommandPayload.Start(UUID.randomUUID().toString(), unitId, BillingMode.FIXED, unit.config?.consoleType ?: ConsoleType.PS3, it)) } }) { Text("Mulai Custom") }
            Text("Open Billing: batas default 360 menit; maksimum 720 menit.", color = Color.LightGray)
            Button(onClick = { send(CommandPayload.Start(UUID.randomUUID().toString(), unitId, BillingMode.OPEN, unit.config?.consoleType ?: ConsoleType.PS3, openLimit)) }) { Text("Mulai Open Billing • " + openLimit + " menit") }
        } else when (snap.status) {
            SessionStatus.RUNNING, SessionStatus.WARNING -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { send(CommandPayload.Pause(UUID.randomUUID().toString())) }) { Text("Jeda (Pause)") }
                    OutlinedButton(onClick = { send(CommandPayload.Stop(UUID.randomUUID().toString())) }) { Text("Hentikan Sesi") }
                }
                if (snap.billingMode != BillingMode.OPEN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 60).forEach { value -> Button(onClick = { send(CommandPayload.Extend(UUID.randomUUID().toString(), value)) }) { Text("+" + value + "m") } }
                    }
                    OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, label = { Text("Menit") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { minutes.toIntOrNull()?.let { send(CommandPayload.Extend(UUID.randomUUID().toString(), it)) } }) { Text("Extend custom") }
                        OutlinedButton(onClick = { minutes.toIntOrNull()?.let { if (it * 60_000L < snap.remainingMs) send(CommandPayload.Reduce(UUID.randomUUID().toString(), it)) else message = "Reduce harus menyisakan waktu lebih dari 0." } }) { Text("Reduce custom") }
                    }
                }
            }
            SessionStatus.PAUSED -> {
                Button(onClick = { send(CommandPayload.Resume(UUID.randomUUID().toString())) }) { Text("Lanjutkan (Resume)") }
                Button(onClick = { send(CommandPayload.Stop(UUID.randomUUID().toString())) }) { Text("Hentikan Sesi") }
            }
            SessionStatus.PAUSED_RECOVERY -> {
                Text("Perlu konfirmasi kasir. Tidak auto-resume.", color = Color(0xFFF97316))
                Button(onClick = { send(CommandPayload.ConfirmRecovery(UUID.randomUUID().toString())) }) { Text("Lanjutkan Sesi") }
                OutlinedButton(onClick = { send(CommandPayload.Stop(UUID.randomUUID().toString(), SessionEndReason.RECOVERY_ABORTED)) }) { Text("Batalkan & Akhiri") }
            }
            SessionStatus.EXPIRED, SessionStatus.STOPPED -> {
                Text("Tagihan akhir: " + formatRupiah(snap.totalPriceIdr), color = Color.White)
                PaymentMethod.entries.forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(paymentLabel(m)) }) }
                Button(onClick = {
                    scope.launch {
                        val p = prefs.read()
                        val result = ledger.updatePaymentMethod(snap.sessionId.orEmpty(), method, "ADMIN_MANUAL", p.adminClientId, System.currentTimeMillis())
                        message = if (result.isSuccess) "Pembayaran dicatat." else (result.exceptionOrNull()?.message ?: "Gagal mencatat pembayaran.")
                    }
                }) { Text("Catat Pembayaran") }
                Button(onClick = { send(CommandPayload.ResetToIdle(UUID.randomUUID().toString())) }) { Text("Selesai & Reset ke Siap Main") }
            }
            SessionStatus.IDLE -> Unit
        }
        Text(message, color = Color(0xFF22D3EE))
    }
}

@Composable
private fun PairingScreen(onBack: () -> Unit) {
    val manager: AdminConnectionManager = koinInject()
    val discovery: NsdDiscoveryClient = koinInject()
    var unitId by remember { mutableStateOf("UNIT-01") }
    var name by remember { mutableStateOf("PlayStation 1") }
    var console by remember { mutableStateOf(ConsoleType.PS4) }
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var secret by remember { mutableStateOf("") }
    var json by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("Scan QR dengan perangkat kamera atau tempel JSON pairing.") }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { discovery.stop() } }
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("PAIRING UNIT", color = Color.White, fontSize = 24.sp); TextButton(onClick = onBack) { Text("Kembali") } }
        Text("Scan QR TV • Cari di WiFi (NSD) • Input Manual IP", color = Color.LightGray)
        OutlinedTextField(json, { json = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Tempel Teks JSON QR") })
        CameraQrPreview(onQrDetected = { scanned -> json = scanned }, modifier = Modifier.fillMaxWidth().height(180.dp))
        Button(onClick = {
            val payload = PairingPayloadCodec.decode(json).getOrNull()
            if (payload == null) feedback = "JSON pairing tidak valid."
            else {
                unitId = payload.unitId; name = payload.unitName; console = payload.consoleType; ip = payload.ip; port = payload.port.toString(); secret = payload.deviceSecret
                feedback = "QR payload terbaca."
            }
        }) { Text("Baca JSON QR") }
        Button(onClick = {
            feedback = "Mencari layanan _elvano._tcp..."
            discovery.start({ found ->
                unitId = found.unitId ?: unitId
                ip = found.host
                port = found.port.toString()
                feedback = "Ditemukan " + found.name + " di " + found.host
            }, { feedback = "NSD error " + it })
        }) { Text("Cari di WiFi (NSD)") }
        OutlinedTextField(unitId, { unitId = it }, label = { Text("Unit ID UNIT-01..06") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(name, { name = it }, label = { Text("Nama unit") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(console == ConsoleType.PS3, { console = ConsoleType.PS3 }, label = { Text("PS3") })
            FilterChip(console == ConsoleType.PS4, { console = ConsoleType.PS4 }, label = { Text("PS4") })
        }
        OutlinedTextField(ip, { ip = it }, label = { Text("IP lokal TV") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(secret, { secret = it }, label = { Text("Token pairing / deviceSecret") }, modifier = Modifier.fillMaxWidth())
        val config = runCatching { PairedUnitConfig(unitId, name, console, ip, port.toInt(), secret) }.getOrNull()
        Button(enabled = config != null, onClick = { scope.launch { feedback = if (manager.testConnection(requireNotNull(config))) "Tes koneksi berhasil." else "Tes koneksi gagal / timeout." } }) { Text("Tes Koneksi") }
        Button(enabled = config != null, onClick = { scope.launch { runCatching { manager.pair(requireNotNull(config)); feedback = "Unit disimpan dan koneksi dimulai." }.onFailure { feedback = it.message ?: "Pairing gagal." } } }) { Text("Simpan & Hubungkan") }
        Text(feedback, color = Color(0xFF22D3EE))
    }
}

@Composable
private fun HistoryScreen(onBack: () -> Unit) {
    val ledger: AdminLedgerRepository = koinInject()
    var selectedDay by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val bounds = remember(selectedDay) { LedgerAggregator.dayBoundsEpochMs(selectedDay) }
    val rows by ledger.observeDailyTransactions(bounds.first, bounds.second).collectAsState(initial = emptyList())
    val summary by ledger.observeDailySummary(bounds.first, bounds.second).collectAsState(initial = null)
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("RIWAYAT TRANSAKSI", color = Color.White, fontSize = 22.sp); TextButton(onClick = onBack) { Text("Kembali") } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { selectedDay -= 86_400_000L }) { Text("‹ Kemarin") }
            OutlinedButton(onClick = { selectedDay = System.currentTimeMillis() }) { Text("Hari Ini") }
            OutlinedButton(onClick = { selectedDay += 86_400_000L }) { Text("Besok ›") }
        }
        summary?.let { Text("Sesi " + it.totalSessions + " • Tagihan " + formatRupiah(it.totalBilledIdr) + " • Dibayar " + formatRupiah(it.totalPaidIdr) + " • Belum " + formatRupiah(it.totalUnpaidIdr), color = Color.LightGray) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2536))) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(row.transaction.unitId + " • " + row.transaction.packageName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(formatEpochTime(row.transaction.startedAtEpochMs) + " – " + formatEpochTime(row.transaction.endedAtEpochMs), color = Color.LightGray)
                        Text(formatRupiah(row.transaction.totalPriceIdr) + " • " + paymentLabel(row.effectivePaymentMethod), color = if (row.effectivePaymentMethod == PaymentMethod.UNPAID) Color(0xFFEF4444) else Color(0xFF22D3EE))
                        Text("Perubahan pembayaran: " + row.paymentHistory.size, color = Color.LightGray)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    val store: AdminPrefsStore = koinInject()
    val scope = rememberCoroutineScope()
    var ps3 by remember { mutableStateOf("5000") }
    var ps4 by remember { mutableStateOf("8000") }
    var max by remember { mutableStateOf("360") }
    var warning by remember { mutableStateOf("5") }
    var feedback by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val p = store.read()
        ps3 = p.defaultHourlyRatePs3Idr.toString(); ps4 = p.defaultHourlyRatePs4Idr.toString()
        max = p.defaultOpenBillingMaxMinutes.toString(); warning = p.warningMinutes.toString()
    }
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("PENGATURAN", color = Color.White, fontSize = 24.sp); TextButton(onClick = onBack) { Text("Kembali") } }
        OutlinedTextField(ps3, { ps3 = it.filter(Char::isDigit) }, label = { Text("Tarif PS3 per jam (Rp)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(ps4, { ps4 = it.filter(Char::isDigit) }, label = { Text("Tarif PS4 per jam (Rp)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(max, { max = it.filter(Char::isDigit) }, label = { Text("Batas Open Billing (60–720 menit), default 360") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(warning, { warning = it.filter(Char::isDigit) }, label = { Text("Ambang peringatan (menit)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            scope.launch {
                val p = store.read()
                val limit = max.toIntOrNull()
                if (limit == null || AdminInputValidation.openBillingLimit(limit) == null) feedback = "Batas harus 60–720 menit. Default tetap 360 menit."
                else {
                    store.write(p.copy(defaultHourlyRatePs3Idr = ps3.toLongOrNull() ?: p.defaultHourlyRatePs3Idr,
                        defaultHourlyRatePs4Idr = ps4.toLongOrNull() ?: p.defaultHourlyRatePs4Idr,
                        defaultOpenBillingMaxMinutes = limit, warningMinutes = (warning.toIntOrNull() ?: 5).coerceIn(1, 30)))
                    feedback = "Pengaturan tersimpan."
                }
            }
        }) { Text("Simpan Pengaturan") }
        Text(feedback, color = Color(0xFF22D3EE))
    }
}
