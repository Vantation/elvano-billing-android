package id.elvano.billing.tv.ui

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import id.elvano.billing.tv.ElvanoTvApp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class ScreenMode { STANDBY, ACTIVE, PAUSED, RECOVERY, TIMEOUT, SETUP }

@Composable
fun BillingScreens() {
    val context = LocalContext.current
    val tracker = (context.applicationContext as? ElvanoTvApp)?.foregroundTracker
    var mode by remember { mutableStateOf(ScreenMode.STANDBY) }
    DisposableEffect(mode) {
        tracker?.setSetupOpen(mode == ScreenMode.SETUP)
        onDispose { tracker?.setSetupOpen(false) }
    }
    var elapsed by remember { mutableStateOf(0L) }
    LaunchedEffect(mode) {
        while (mode == ScreenMode.ACTIVE) {
            delay(1_000L)
            elapsed += 1_000L
        }
    }
    Surface(color = Color(0xFF101820), modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text("ELVANO STATION", color = Color.White, fontSize = 25.sp) }
            item {
                when (mode) {
                    ScreenMode.STANDBY -> StandbyScreen()
                    ScreenMode.ACTIVE -> ActiveTimerScreen("PAKET 2 JAM", "Rp20.000", 7_200_000L - elapsed)
                    ScreenMode.PAUSED -> PausedScreen()
                    ScreenMode.RECOVERY -> RecoveryScreen()
                    ScreenMode.TIMEOUT -> TimeoutLockScreen()
                    ScreenMode.SETUP -> SetupDiagnosticsScreen()
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FocusButton("Standby") { mode = ScreenMode.STANDBY }
                    FocusButton("Mulai demo") { elapsed = 0L; mode = ScreenMode.ACTIVE }
                    FocusButton("Pause") { mode = ScreenMode.PAUSED }
                    FocusButton("Recovery") { mode = ScreenMode.RECOVERY }
                    FocusButton("Timeout") { mode = ScreenMode.TIMEOUT }
                    FocusButton("Setup") { mode = ScreenMode.SETUP }
                }
            }
        }
    }
}

@Composable
fun StandbyScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("UNIT-01", color = Color.White, fontSize = 40.sp)
        Text("Server lokal  •  192.168.1.10:8080", color = Color(0xFFB9C7D5), fontSize = 20.sp)
        Text("Scan QR untuk pairing kasir", color = Color.White)
        PairingQr("elvano://pair?unit=UNIT-01&host=192.168.1.10&port=8080")
    }
}

@Composable
fun ActiveTimerScreen(packageName: String, price: String, remainingMs: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(packageName, color = Color.White, fontSize = 24.sp)
            Spacer(Modifier.weight(1f))
            Text("OFFLINE", color = Color(0xFF9AA7B2), fontSize = 11.sp)
        }
        Text(price, color = Color(0xFF70E1A1), fontSize = 22.sp)
        Text(formatTime(remainingMs), color = Color.White, fontSize = 68.sp)
    }
}

@Composable fun PausedScreen() = MessageScreen("SESI DIJEDA", "Lanjutkan dari aplikasi kasir.")
@Composable fun RecoveryScreen() = MessageScreen("PAUSED RECOVERY", "Perangkat baru menyala. Konfirmasi manual diperlukan; sesi tidak auto-resume.")
@Composable fun TimeoutLockScreen() = MessageScreen("WAKTU HABIS", "Sesi terkunci. Hubungi kasir untuk reset unit.")

@Composable
fun SetupDiagnosticsScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("SETUP & DIAGNOSTIK", color = Color.White, fontSize = 28.sp)
        Text("Izin jaringan lokal: periksa status izin perangkat.", color = Color.White)
        Text("WebSocket: ws://IP-TV:8080/ws", color = Color.White)
        Text("Tes koneksi: jalankan dari aplikasi kasir pada LAN yang sama.", color = Color.White)
    }
}

@Composable
private fun MessageScreen(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Color.White, fontSize = 36.sp)
        Text(subtitle, color = Color(0xFFB9C7D5), fontSize = 19.sp)
    }
}

@Composable
private fun PairingQr(value: String) {
    val matrix = remember(value) { QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 25, 25) }
    Canvas(Modifier.size(150.dp).background(Color.White).padding(8.dp)) {
        val cell = size.width / matrix.width
        for (x in 0 until matrix.width) for (y in 0 until matrix.height) {
            if (matrix[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell, cell))
        }
    }
}

@Composable
private fun FocusButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Button(onClick = onClick, modifier = Modifier.onFocusChanged { focused = it.isFocused }.focusable()) {
        Text(if (focused) "▣ $label" else label)
    }
}

private fun formatTime(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1_000L
    return "%02d:%02d:%02d".format(total / 3600L, total % 3600L / 60L, total % 60L)
}
