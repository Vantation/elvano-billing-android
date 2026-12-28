package id.elvano.billing.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import id.elvano.billing.core.network.NsdAdvertiser
import id.elvano.billing.tv.ElvanoTvApp
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.overlay.HdmiOverlayController
import id.elvano.billing.tv.overlay.OverlayModeResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.inject

class TvBillingService : Service() {
    private val controller: TvSessionController by inject()
    private val configStore: TvConfigStore by inject()
    private val advertiser: NsdAdvertiser by inject()
    private val overlay: HdmiOverlayController by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val foregroundRequestedForSessions = mutableSetOf<String>()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(8080, notification())
        scope.launch {
            controller.startServer()
            var advertisedUnitId: String? = null
            while (isActive) {
                val config = configStore.get()
                if (advertisedUnitId != config.unitId) {
                    if (advertisedUnitId != null) advertiser.stop()
                    advertiser.start(config.unitId)
                    advertisedUnitId = config.unitId
                }
                controller.refreshNow()
                val snapshot = controller.snapshot.value
                val tracker = (application as ElvanoTvApp).foregroundTracker
                val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@TvBillingService)
                val decision = OverlayModeResolver.resolve(
                    snapshot.status,
                    tracker.isAppInForeground.value,
                    tracker.isSetupOpen.value,
                    config.hudOverlayEnabled,
                    canDraw,
                    overlay.previewActive
                )
                overlay.render(decision.mode, snapshot, config.hudCorner)
                val sessionId = snapshot.sessionId
                if (decision.needsBringMainActivityToFront && sessionId != null &&
                    foregroundRequestedForSessions.add(sessionId)) {
                    startActivity(Intent(this@TvBillingService, id.elvano.billing.tv.MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    })
                }
                delay(1_000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        overlay.destroy()
        advertiser.stop()
        runBlocking { controller.stopServer() }
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("elvano_billing", "Elvano Billing", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(): Notification =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, "elvano_billing")
            .setContentTitle("Elvano Billing aktif").setContentText("Server LAN berjalan di port 8080")
            .setSmallIcon(android.R.drawable.stat_sys_upload_done).build()
        else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Elvano Billing aktif").setContentText("Server LAN berjalan di port 8080")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done).build()
        }
}
