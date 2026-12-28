package id.elvano.billing.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import id.elvano.billing.core.network.PairingPayload
import id.elvano.billing.core.network.PairingPayloadCodec
import id.elvano.billing.core.ui.format.formatCountdown
import id.elvano.billing.core.ui.format.formatRupiah
import id.elvano.billing.core.ui.theme.ElvanoColors
import id.elvano.billing.core.ui.theme.statusColor
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.SessionSnapshot
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.config.TvDeviceConfig
import id.elvano.billing.tv.service.TvSessionController
import id.elvano.billing.tv.ui.util.NetworkIpHelper
import id.elvano.billing.tv.ui.util.QrCodeGenerator
import kotlinx.coroutines.launch

@Composable
fun TvBillingRootScreen(controller: TvSessionController, configStore: TvConfigStore) {
    val snapshot by controller.snapshot.collectAsState()
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf<TvDeviceConfig?>(null) }
    var setup by remember { mutableStateOf(false) }
    var confirmToken by remember { mutableStateOf(false) }
    var ip by remember { mutableStateOf(NetworkIpHelper.activeIpv4()) }
    LaunchedEffect(Unit) { config = configStore.get() }
    BackHandler(enabled = setup || snapshot.status != SessionStatus.IDLE) { if (setup) setup = false }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A2B3A), ElvanoColors.Background), radius = 1200f))) {
        if (setup && config != null && snapshot.status == SessionStatus.IDLE) {
            SetupScreen(config!!, ip, confirmToken, { confirmToken = it }, {
                config = it
                scope.launch { configStore.update(it) }
            }, { ip = NetworkIpHelper.activeIpv4() }, { setup = false })
        } else when (snapshot.status) {
            SessionStatus.IDLE -> StandbyScreen(config, ip) { setup = true }
            SessionStatus.RUNNING, SessionStatus.WARNING -> ActiveScreen(config, snapshot)
            SessionStatus.PAUSED -> MessageScreen("SESI DIJEDA", formatCountdown(snapshot.remainingMs), snapshot.packageName.orEmpty())
            SessionStatus.PAUSED_RECOVERY -> MessageScreen("MENUNGGU KONFIRMASI KASIR", "Perangkat baru menyala ulang. Sesi tidak auto-resume. Sisa checkpoint: " + formatCountdown(snapshot.remainingMs))
            SessionStatus.EXPIRED, SessionStatus.STOPPED -> MessageScreen(
                if (snapshot.status == SessionStatus.EXPIRED) "WAKTU HABIS" else "SESI DIHENTIKAN",
                "TOTAL BIAYA  " + formatRupiah(snapshot.totalPriceIdr) + "  •  Hubungi kasir untuk selesai"
            )
        }
    }
}

@Composable
private fun StandbyScreen(config: TvDeviceConfig?, ip: String?, onSetup: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp), verticalArrangement = Arrangement.Center) {
        Text("ELVANO STATION", color = ElvanoColors.Cyan, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(config?.unitId ?: "UNIT-01", color = ElvanoColors.TextPrimary, fontSize = 62.sp, fontWeight = FontWeight.Bold)
        Text(config?.consoleType?.name ?: "PS3", color = ElvanoColors.TextSecondary, fontSize = 24.sp)
        Pill("SIAP MAIN", ElvanoColors.Slate)
        Spacer(Modifier.height(18.dp))
        Text("LAN  " + (ip ?: "Belum terhubung LAN") + ":8080", color = ElvanoColors.TextSecondary, fontSize = 18.sp)
        Text("ADMIN OFFLINE", color = ElvanoColors.TextMuted, fontSize = 16.sp)
        Spacer(Modifier.height(24.dp))
        FocusButton("Pengaturan & QR Pairing", onSetup)
    }
}

@Composable
private fun ActiveScreen(config: TvDeviceConfig?, snapshot: SessionSnapshot) {
    val accent = statusColor(snapshot.status, snapshot.warningStage)
    Column(Modifier.fillMaxSize().padding(48.dp), verticalArrangement = Arrangement.Center) {
        Text((config?.unitId ?: snapshot.unitId) + "  •  " + (config?.consoleType?.name ?: snapshot.consoleType?.name.orEmpty()), color = ElvanoColors.TextSecondary, fontSize = 20.sp)
        Text(snapshot.packageName ?: "SESI BERJALAN", color = ElvanoColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(formatRupiah(snapshot.totalPriceIdr), color = accent, fontSize = 24.sp)
        Spacer(Modifier.height(24.dp))
        Text(formatCountdown(snapshot.remainingMs), color = accent, fontSize = 96.sp, fontWeight = FontWeight.Bold)
        if (snapshot.status == SessionStatus.WARNING) Pill("SISA WAKTU HAMPIR HABIS", accent)
        Text("ADMIN OFFLINE", color = ElvanoColors.TextMuted, fontSize = 16.sp)
    }
}

@Composable
private fun MessageScreen(title: String, detail: String, extra: String = "") {
    Column(Modifier.fillMaxSize().padding(48.dp).background(if (title.contains("HABIS") || title.contains("DIHENTIKAN")) Color(0xFF260D14) else Color.Transparent), verticalArrangement = Arrangement.Center) {
        Text(title, color = if (title.contains("HABIS") || title.contains("DIHENTIKAN")) ElvanoColors.Red else ElvanoColors.TextPrimary, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text(detail, color = ElvanoColors.TextSecondary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(extra, color = ElvanoColors.TextSecondary, fontSize = 20.sp)
    }
}

@Composable
private fun SetupScreen(initial: TvDeviceConfig, ip: String?, confirmToken: Boolean, onConfirmToken: (Boolean) -> Unit,
    onUpdate: (TvDeviceConfig) -> Unit, onRefresh: () -> Unit, onBack: () -> Unit) {
    var value by remember(initial) { mutableStateOf(initial) }
    val json = PairingPayloadCodec.encode(PairingPayload(unitId = value.unitId, unitName = value.unitName,
        consoleType = value.consoleType, ip = ip ?: "0.0.0.0", deviceSecret = value.deviceSecret)).getOrNull().orEmpty()
    val qr = remember(json) { if (ip == null) null else QrCodeGenerator.generate(json, 340).asImageBitmap() }
    Row(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(0.9f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("PAIRING KASIR", color = ElvanoColors.Cyan, fontSize = 25.sp)
            if (qr != null) androidx.compose.foundation.Image(qr, null, Modifier.size(290.dp).background(Color.White).padding(8.dp))
            Text((ip ?: "Belum terhubung") + ":8080", color = ElvanoColors.TextPrimary, fontSize = 18.sp)
            Text(value.unitId, color = ElvanoColors.TextSecondary, fontSize = 18.sp)
        }
        LazyColumn(Modifier.weight(1.1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            item { Text("PENGATURAN UNIT", color = ElvanoColors.TextPrimary, fontSize = 26.sp) }
            items(6) { index ->
                FocusButton("UNIT-0" + (index + 1), {
                    value = value.copy(unitId = "UNIT-0" + (index + 1))
                    onUpdate(value)
                })
            }
            item { FocusButton("Konsol: " + value.consoleType.name, {
                value = value.copy(consoleType = if (value.consoleType == ConsoleType.PS3) ConsoleType.PS4 else ConsoleType.PS3)
                onUpdate(value)
            }) }
            item { FocusButton("Peringatan suara: " + if (value.warningAudioEnabled) "AKTIF" else "NONAKTIF", {
                value = value.copy(warningAudioEnabled = !value.warningAudioEnabled)
                onUpdate(value)
            }) }
            item { Text("Diagnostik LAN: " + (ip ?: "Belum terhubung") + " • Port 8080", color = ElvanoColors.TextSecondary, fontSize = 17.sp) }
            item { FocusButton("Segarkan IP / Diagnostik", onRefresh) }
            item { FocusButton("Buat Ulang Token Pairing", { onConfirmToken(true) }) }
            if (confirmToken) item {
                Text("Token lama akan tidak berlaku. Konfirmasi?", color = ElvanoColors.WarnOneMinute, fontSize = 16.sp)
                FocusButton("Konfirmasi buat token", {
                    val bytes = ByteArray(32).also(java.security.SecureRandom()::nextBytes)
                    val secret = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
                    value = value.copy(deviceSecret = secret)
                    onUpdate(value)
                    onConfirmToken(false)
                })
                FocusButton("Batalkan", { onConfirmToken(false) })
            }
            item { FocusButton("Kembali ke Layar Siaga", onBack) }
        }
    }
}

@Composable
private fun Pill(label: String, color: Color) {
    val shape = RoundedCornerShape(8.dp)
    Box(modifier = Modifier.background(color.copy(alpha = 0.16f), shape).border(BorderStroke(1.dp, color), shape).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(label, color = color, fontSize = 16.sp)
    }
}

@Composable
private fun FocusButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "focus")
    Button(onClick = onClick, modifier = Modifier.scale(scale).onFocusChanged { focused = it.isFocused }
        .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else ElvanoColors.Border, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))) {
        Text(label, color = ElvanoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}
