package id.elvano.billing.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.room.Room
import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.tv.config.DataStoreTvConfigStore
import id.elvano.billing.tv.data.SessionCheckpointStore
import id.elvano.billing.tv.local.RoomTvStateCheckpointStore
import id.elvano.billing.tv.local.TvBillingDatabase
import id.elvano.billing.tv.network.TvWebSocketServer
import id.elvano.billing.tv.ElvanoTvApp
import id.elvano.billing.tv.hdmi.AndroidHdmiInputController
import id.elvano.billing.tv.hdmi.HdmiSwitchCoordinator
import id.elvano.billing.tv.overlay.HdmiOverlayController
import id.elvano.billing.tv.overlay.OverlayModeResolver
import id.elvano.billing.tv.overlay.OverlayDisplayMode
import android.provider.Settings
import id.elvano.billing.core.network.NsdAdvertiser
import kotlinx.coroutines.*

class TvBillingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: io.ktor.server.engine.EmbeddedServer<*, *>? = null
    private var advertiser: NsdAdvertiser? = null
    private var database: TvBillingDatabase? = null
    private var hdmiCoordinator: HdmiSwitchCoordinator? = null
    private var overlayController: HdmiOverlayController? = null
    private val foregroundRequestedForSessions = mutableSetOf<String>()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(8080, notification())
        scope.launch {
            val deviceConfig = DataStoreTvConfigStore(this@TvBillingService).get()
            val db = Room.databaseBuilder(applicationContext, TvBillingDatabase::class.java, "elvano_tv_billing.db").build()
            database = db
            val checkpoint = RoomTvStateCheckpointStore(db, { android.os.SystemClock.elapsedRealtime() }, { System.currentTimeMillis() },
                { android.provider.Settings.Global.getLong(contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0L) })
            var saved = checkpoint.load(deviceConfig.unitId)
            if (saved == null) {
                val legacy = SessionCheckpointStore(this@TvBillingService).load().first
                if (legacy != null) {
                    checkpoint.save(legacy)
                    saved = legacy
                }
            }
            val machine = SessionStateMachine(saved?.unitId ?: deviceConfig.unitId)
            if (saved != null) machine.restoreCheckpoint(saved)
            val hdmi = HdmiSwitchCoordinator(AndroidHdmiInputController(applicationContext))
            hdmiCoordinator = hdmi
            val overlay = HdmiOverlayController(applicationContext)
            overlayController = overlay
            val tracker = (application as ElvanoTvApp).foregroundTracker
            val wsServer = TvWebSocketServer(machine, { "0000" }, { state ->
                checkpoint.save(state)
                if (state.finalized) checkpoint.archiveFinalizedSession(state)
                if (state.status == id.elvano.billing.protocol.model.SessionStatus.IDLE) hdmi.onSessionReturnedToIdle()
            }, { sessionId, _ ->
                hdmi.onStartSessionEvent(
                    sessionId,
                    deviceConfig.autoSwitchHdmiEnabled,
                    deviceConfig.selectedHdmiInputId,
                    deviceConfig.fallbackLiveTvPackage
                )
            })
            server = wsServer.start()
            advertiser = NsdAdvertiser(this@TvBillingService).also { it.start(saved?.unitId ?: deviceConfig.unitId) }
            while (isActive) {
                delay(1_000L)
                wsServer.refreshNow()
                val snapshot = wsServer.stateSnapshot.value
                val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@TvBillingService)
                val decision = OverlayModeResolver.resolve(
                    snapshot.status,
                    tracker.isAppInForeground.value,
                    tracker.isSetupOpen.value,
                    deviceConfig.hudOverlayEnabled,
                    canDraw,
                    overlay.previewActive
                )
                overlay.render(decision.mode, snapshot, deviceConfig.hudCorner)
                val finalizedSessionId = snapshot.sessionId
                if (decision.needsBringMainActivityToFront && finalizedSessionId != null &&
                    foregroundRequestedForSessions.add(finalizedSessionId)) {
                    startActivity(Intent(this@TvBillingService, id.elvano.billing.tv.MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    })
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        overlayController?.destroy()
        advertiser?.stop()
        server?.stop(500, 1_000)
        database?.close()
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
