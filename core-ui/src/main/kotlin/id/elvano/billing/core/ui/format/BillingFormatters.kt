package id.elvano.billing.core.ui.format

import id.elvano.billing.protocol.model.PaymentMethod
import id.elvano.billing.protocol.model.SessionStatus
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

fun formatCountdown(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1_000L
    return String.format(Locale.US, "%02d:%02d:%02d", totalSeconds / 3_600L, (totalSeconds / 60L) % 60L, totalSeconds % 60L)
}

fun formatDurationMinutes(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hours = safe / 60
    val remainder = safe % 60
    return when {
        hours == 0 -> "$remainder Menit"
        remainder == 0 -> "$hours Jam"
        else -> "$hours Jam $remainder Menit"
    }
}

fun formatRupiah(amountIdr: Long): String {
    val digits = amountIdr.coerceAtLeast(0L).toString()
    val grouped = StringBuilder()
    digits.forEachIndexed { index, char ->
        if (index > 0 && (digits.length - index) % 3 == 0) grouped.append('.')
        grouped.append(char)
    }
    return "Rp $grouped"
}

fun formatEpochTime(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("HH:mm", Locale("id", "ID")).apply { this.timeZone = timeZone }.format(epochMs)

fun formatEpochDate(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).apply { this.timeZone = timeZone }.format(epochMs)

fun statusLabel(status: SessionStatus): String = when (status) {
    SessionStatus.IDLE -> "Siap Main"
    SessionStatus.RUNNING -> "Aktif"
    SessionStatus.WARNING -> "Hampir Habis"
    SessionStatus.PAUSED -> "Dijeda"
    SessionStatus.PAUSED_RECOVERY -> "Perlu Konfirmasi"
    SessionStatus.EXPIRED -> "Waktu Habis"
    SessionStatus.STOPPED -> "Dihentikan"
}

fun paymentLabel(method: PaymentMethod): String = when (method) {
    PaymentMethod.CASH -> "Tunai"
    PaymentMethod.TRANSFER, PaymentMethod.BANK_TRANSFER -> "Transfer"
    PaymentMethod.QRIS -> "QRIS"
    PaymentMethod.UNPAID -> "Belum Bayar"
    PaymentMethod.OTHER -> "Lainnya"
}
