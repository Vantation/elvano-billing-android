package id.elvano.billing.tv.overlay

import id.elvano.billing.protocol.model.SessionStatus

enum class OverlayDisplayMode { HIDDEN, COMPACT_HUD, PAUSED_BANNER, RECOVERY_BANNER, TIMEOUT_LOCK, PREVIEW_HUD }
data class OverlayDecision(val mode: OverlayDisplayMode, val needsBringMainActivityToFront: Boolean = false)

object OverlayModeResolver {
    fun resolve(
        status: SessionStatus,
        isAppInForeground: Boolean,
        isSetupOpen: Boolean,
        hudOverlayEnabled: Boolean,
        canDrawOverlays: Boolean,
        isPreviewActive: Boolean
    ): OverlayDecision {
        if (isPreviewActive) return OverlayDecision(if (canDrawOverlays) OverlayDisplayMode.PREVIEW_HUD else OverlayDisplayMode.HIDDEN)
        if (status == SessionStatus.IDLE || isSetupOpen) return OverlayDecision(OverlayDisplayMode.HIDDEN)
        if (status == SessionStatus.EXPIRED || status == SessionStatus.STOPPED) {
            return when {
                isAppInForeground -> OverlayDecision(OverlayDisplayMode.HIDDEN)
                canDrawOverlays -> OverlayDecision(OverlayDisplayMode.TIMEOUT_LOCK)
                else -> OverlayDecision(OverlayDisplayMode.HIDDEN, true)
            }
        }
        if (isAppInForeground || !hudOverlayEnabled || !canDrawOverlays) return OverlayDecision(OverlayDisplayMode.HIDDEN)
        return OverlayDecision(
            when (status) {
                SessionStatus.RUNNING, SessionStatus.WARNING -> OverlayDisplayMode.COMPACT_HUD
                SessionStatus.PAUSED -> OverlayDisplayMode.PAUSED_BANNER
                SessionStatus.PAUSED_RECOVERY -> OverlayDisplayMode.RECOVERY_BANNER
                else -> OverlayDisplayMode.HIDDEN
            }
        )
    }
}
