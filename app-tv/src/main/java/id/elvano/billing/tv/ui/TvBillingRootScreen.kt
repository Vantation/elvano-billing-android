package id.elvano.billing.tv.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import id.elvano.billing.tv.config.HudCorner
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.config.TvDeviceConfig
import id.elvano.billing.tv.hdmi.HdmiInputController
import id.elvano.billing.tv.hdmi.HdmiSwitchCoordinator
import id.elvano.billing.tv.service.TvSessionController
import id.elvano.billing.tv.ui.util.NetworkIpHelper
import id.elvano.billing.tv.ui.util.QrCodeGenerator
import kotlinx.coroutines.launch

@Composable
fun TvBillingRootScreen(
    controller: TvSessionController,
    configStore: TvConfigStore,
    hdmiInputController: HdmiInputController,
    hdmiCoordinator: HdmiSwitchCoordinator
) {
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
            SetupScreen(
                config!!, ip, confirmToken, hdmiInputController, hdmiCoordinator,
                { confirmToken = it },
                { config = it; scope.launch { configStore.update(it) } },
                { ip = NetworkIpHelper.activeIpv4() },
                { setup = false }
            )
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
private fun SetupScreen(
    initial: TvDeviceConfig,
    ip: String?,
    confirmToken: Boolean,
    hdmiInputController: HdmiInputController,
    hdmiCoordinator: HdmiSwitchCoordinator,
    onConfirmToken: (Boolean) -> Unit,
    onUpdate: (TvDeviceConfig) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var value by remember(initial) { mutableStateOf(initial) }
    var hdmiResult by remember { mutableStateOf<String?>(null) }
    val hdmiInputs = remember { hdmiInputController.getAvailableHdmiInputs() }
    val json = PairingPayloadCodec.encode(PairingPayload(
        unitId = value.unitId, unitName = value.unitName, consoleType = value.consoleType,
        ip = ip ?: "0.0.0.0", deviceSecret = value.deviceSecret
    )).getOrNull().orEmpty()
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
            item { FocusButton("HUD overlay: " + if (value.hudOverlayEnabled) "AKTIF" else "NONAKTIF", {
                value = value.copy(hudOverlayEnabled = !value.hudOverlayEnabled)
                onUpdate(value)
            }) }
            item { FocusButton("Posisi HUD: " + value.hudCorner.name, {
                val corners = HudCorner.values()
                value = value.copy(hudCorner = corners[(value.hudCorner.ordinal + 1) % corners.size])
                onUpdate(value)
            }) }
            item { FocusButton("Auto pindah HDMI: " + if (value.autoSwitchHdmiEnabled) "AKTIF" else "NONAKTIF", {
                value = value.copy(autoSwitchHdmiEnabled = !value.autoSwitchHdmiEnabled)
                onUpdate(value)
            }) }
            item { Text("INPUT HDMI TERDETEKSI", color = ElvanoColors.Cyan, fontSize = 18.sp) }
            if (hdmiInputs.isEmpty()) item {
                Text("Tidak ada input HDMI TIF yang terdeteksi pada perangkat ini.", color = ElvanoColors.TextSecondary, fontSize = 16.sp)
            }
            items(hdmiInputs) { input ->
                FocusButton(
                    (if (input.isConnected) "● " else "○ ") + input.label +
                        if (value.selectedHdmiInputId == input.inputId) "  [DIPILIH]" else "",
                    {
                        value = value.copy(selectedHdmiInputId = input.inputId, selectedHdmiLabel = input.label)
                        onUpdate(value)
                    }
                )
            }
            item {
                Text("Fallback Live TV package (opsional)", color = ElvanoColors.TextSecondary, fontSize = 16.sp)
                BasicTextField(
                    value = value.fallbackLiveTvPackage.orEmpty(),
                    onValueChange = {
                        value = value.copy(fallbackLiveTvPackage = it.ifBlank { null })
                        onUpdate(value)
                    },
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF263747)).padding(10.dp)
                )
            }
            item {
                FocusButton("Tes pindah HDMI sekarang", {
                    hdmiResult = hdmiCoordinator.testSwitchNow(value.selectedHdmiInputId, value.fallbackLiveTvPackage).toString()
                })
                hdmiResult?.let { Text("Hasil tes: $it", color = ElvanoColors.TextSecondary, fontSize = 15.sp) }
            }
            item {
                FocusButton("Izin tampilkan HUD / overlay", {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                })
            }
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
        .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else ElvanoColors.Border, RoundedCornerShape(8.dp))) {
        Text(label, color = ElvanoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}
