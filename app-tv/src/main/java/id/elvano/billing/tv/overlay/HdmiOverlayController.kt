package id.elvano.billing.tv.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import id.elvano.billing.protocol.model.SessionSnapshot
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.tv.config.HudCorner

class HdmiOverlayController(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var root: LinearLayout? = null
    private var mode = OverlayDisplayMode.HIDDEN
    private var corner = HudCorner.TOP_RIGHT
    private var attached = false
    private var previewRunnable: Runnable? = null
    @Volatile var previewActive: Boolean = false
        private set

    fun startPreview(durationMs: Long = 5_000L) {
        handler.post {
            previewActive = true
            render(OverlayDisplayMode.PREVIEW_HUD, null, corner)
            previewRunnable?.let(handler::removeCallbacks)
            previewRunnable = Runnable { previewActive = false; hideNow() }.also { handler.postDelayed(it, durationMs.coerceAtLeast(1L)) }
        }
    }

    fun render(nextMode: OverlayDisplayMode, snapshot: SessionSnapshot?, nextCorner: HudCorner) {
        handler.post {
            if (nextMode == OverlayDisplayMode.HIDDEN) { hideNow(); return@post }
            val existing = root
            if (existing != null && mode == nextMode && corner == nextCorner && attached && existing.isAttachedToWindow) {
                populate(existing, nextMode, snapshot)
                return@post
            }
            hideNow()
            val view = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
                background = GradientDrawable().apply {
                    setColor(if (nextMode == OverlayDisplayMode.TIMEOUT_LOCK) 0xF21B0A0D.toInt() else 0xE61B2633.toInt())
                    cornerRadius = dp(12).toFloat()
                }
            }
            populate(view, nextMode, snapshot)
            val full = nextMode == OverlayDisplayMode.TIMEOUT_LOCK
            val flags = if (full) WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            @Suppress("DEPRECATION")
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
            val params = WindowManager.LayoutParams(
                if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
                if (full) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
                type, flags, PixelFormat.TRANSLUCENT
            ).apply {
                gravity = if (full) Gravity.CENTER else when (nextCorner) {
                    HudCorner.TOP_RIGHT -> Gravity.TOP or Gravity.END
                    HudCorner.TOP_LEFT -> Gravity.TOP or Gravity.START
                    HudCorner.BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.END
                    HudCorner.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.START
                }
                if (!full) { x = dp(24); y = dp(16) }
            }
            try {
                manager.addView(view, params)
                root = view
                mode = nextMode
                corner = nextCorner
                attached = true
            } catch (_: RuntimeException) {
                root = null
                mode = OverlayDisplayMode.HIDDEN
                attached = false
            }
        }
    }

    fun hide() { handler.post { hideNow() } }

    fun destroy() {
        handler.post {
            previewRunnable?.let(handler::removeCallbacks)
            previewRunnable = null
            previewActive = false
            hideNow()
        }
    }

    private fun populate(view: LinearLayout, displayMode: OverlayDisplayMode, snapshot: SessionSnapshot?) {
        view.removeAllViews()
        val title = when (displayMode) {
            OverlayDisplayMode.TIMEOUT_LOCK -> if (snapshot?.status == SessionStatus.STOPPED) "SESI DIHENTIKAN" else "WAKTU HABIS"
            OverlayDisplayMode.PAUSED_BANNER -> "SESI DIJEDA"
            OverlayDisplayMode.RECOVERY_BANNER -> "MENUNGGU KONFIRMASI KASIR"
            OverlayDisplayMode.PREVIEW_HUD -> "PREVIEW HUD"
            else -> snapshot?.unitId ?: "ELVANO"
        }
        addText(view, title, 16f, true)
        addText(view, formatTime(snapshot?.remainingMs ?: 0L), if (displayMode == OverlayDisplayMode.TIMEOUT_LOCK) 40f else 26f, true)
        if (displayMode == OverlayDisplayMode.COMPACT_HUD) {
            if (snapshot?.billingMode?.name == "OPEN") addText(view, "OPEN", 11f, true)
            if (snapshot?.status == SessionStatus.WARNING) addText(view, "HAMPIR HABIS", 12f, true, 0xFFF59E0B.toInt())
            addText(view, "OFFLINE", 10f, true, 0xFFB46B70.toInt())
        }
        if (displayMode == OverlayDisplayMode.TIMEOUT_LOCK) {
            addText(view, snapshot?.packageName ?: "Paket tidak tercatat", 18f, false)
            addText(view, "TOTAL BIAYA  Rp" + (snapshot?.totalPriceIdr ?: 0L), 24f, true)
            addText(view, "Hubungi kasir untuk lanjut bermain / selesai", 16f, false)
        }
    }

    private fun addText(parent: LinearLayout, value: String, size: Float, bold: Boolean, color: Int = 0xFFFFFFFF.toInt()) {
        parent.addView(TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) fontFeatureSettings = "tnum"
        })
    }

    private fun hideNow() {
        val view = root
        if (view != null && (attached || view.isAttachedToWindow)) {
            try { manager.removeView(view) } catch (_: IllegalArgumentException) { } catch (_: RuntimeException) { }
        }
        root = null
        mode = OverlayDisplayMode.HIDDEN
        attached = false
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
    private fun formatTime(ms: Long): String {
        val seconds = ms.coerceAtLeast(0L) / 1000L
        return "%02d:%02d:%02d".format(seconds / 3600L, seconds % 3600L / 60L, seconds % 60L)
    }
}
