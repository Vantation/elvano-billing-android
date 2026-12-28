package id.elvano.billing.core.ui.theme

import androidx.compose.ui.graphics.Color
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.protocol.model.WarningStage

object ElvanoColors {
    val Background = Color(0xFF0B0F17)
    val Surface = Color(0xFF131A26)
    val SurfaceElevated = Color(0xFF1C2536)
    val Border = Color(0xFF2B374D)
    val Cyan = Color(0xFF22D3EE)
    val Slate = Color(0xFF94A3B8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF94A3B8)
    val Emerald = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val Orange = Color(0xFFF97316)
    val Red = Color(0xFFEF4444)
    val Blue = Color(0xFF60A5FA)
    val WarnOneMinute = Color(0xFFFB923C)
}

fun statusColor(status: SessionStatus, warningStage: WarningStage = WarningStage.NONE): Color = when (status) {
    SessionStatus.IDLE -> ElvanoColors.Slate
    SessionStatus.RUNNING -> ElvanoColors.Emerald
    SessionStatus.WARNING -> if (warningStage == WarningStage.ONE_MINUTE) ElvanoColors.WarnOneMinute else ElvanoColors.Amber
    SessionStatus.PAUSED -> ElvanoColors.Blue
    SessionStatus.PAUSED_RECOVERY -> ElvanoColors.Orange
    SessionStatus.EXPIRED, SessionStatus.STOPPED -> ElvanoColors.Red
}

fun linkColor(connected: Boolean): Color = if (connected) ElvanoColors.Emerald else ElvanoColors.Slate
