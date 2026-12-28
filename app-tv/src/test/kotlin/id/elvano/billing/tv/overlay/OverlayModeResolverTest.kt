package id.elvano.billing.tv.overlay

import id.elvano.billing.protocol.model.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayModeResolverTest {
    private fun resolve(status: SessionStatus, foreground: Boolean = false, setup: Boolean = false, enabled: Boolean = true, permission: Boolean = true, preview: Boolean = false) =
        OverlayModeResolver.resolve(status, foreground, setup, enabled, permission, preview)

    @Test fun idleAndSetupAreHidden() {
        assertEquals(OverlayDisplayMode.HIDDEN, resolve(SessionStatus.IDLE).mode)
        assertEquals(OverlayDisplayMode.HIDDEN, resolve(SessionStatus.IDLE, foreground = true).mode)
        assertEquals(OverlayDisplayMode.HIDDEN, resolve(SessionStatus.RUNNING, setup = true).mode)
    }

    @Test fun foregroundSuppressesAllSessionOverlays() {
        SessionStatus.values().filter { it != SessionStatus.IDLE }.forEach {
            assertEquals(OverlayDisplayMode.HIDDEN, resolve(it, foreground = true).mode)
        }
    }

    @Test fun backgroundSessionStatesMapToExpectedModes() {
        assertEquals(OverlayDisplayMode.COMPACT_HUD, resolve(SessionStatus.RUNNING).mode)
        assertEquals(OverlayDisplayMode.COMPACT_HUD, resolve(SessionStatus.WARNING).mode)
        assertEquals(OverlayDisplayMode.PAUSED_BANNER, resolve(SessionStatus.PAUSED).mode)
        assertEquals(OverlayDisplayMode.RECOVERY_BANNER, resolve(SessionStatus.PAUSED_RECOVERY).mode)
        val expired = resolve(SessionStatus.EXPIRED)
        assertEquals(OverlayDisplayMode.TIMEOUT_LOCK, expired.mode)
        assertFalse(expired.needsBringMainActivityToFront)
        assertEquals(OverlayDisplayMode.TIMEOUT_LOCK, resolve(SessionStatus.STOPPED).mode)
    }

    @Test fun finalizedSessionWithoutOverlayPermissionRequestsActivity() {
        val result = resolve(SessionStatus.STOPPED, permission = false)
        assertEquals(OverlayDisplayMode.HIDDEN, result.mode)
        assertTrue(result.needsBringMainActivityToFront)
    }

    @Test fun previewRequiresOverlayPermission() {
        assertEquals(OverlayDisplayMode.PREVIEW_HUD, resolve(SessionStatus.IDLE, preview = true).mode)
        assertEquals(OverlayDisplayMode.HIDDEN, resolve(SessionStatus.IDLE, preview = true, permission = false).mode)
    }
}
