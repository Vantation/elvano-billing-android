package id.elvano.billing.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.tv.data.SessionCheckpointStore
import id.elvano.billing.tv.network.TvWebSocketServer
import id.elvano.billing.core.network.NsdAdvertiser
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TvBillingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: io.ktor.server.engine.EmbeddedServer<*, *>? = null
    private var advertiser: NsdAdvertiser? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(8080, notification())
        scope.launch {
            val checkpoint = SessionCheckpointStore(this@TvBillingService)
            val (saved, _) = checkpoint.load()
            val machine = SessionStateMachine(saved?.unitId ?: "UNIT-01")
            if (saved != null) machine.restoreCheckpoint(saved)
            val wsServer = TvWebSocketServer(machine, { "0000" }) { state -> checkpoint.save(state) }
            server = wsServer.start()
            advertiser = NsdAdvertiser(this@TvBillingService).also { it.start(saved?.unitId ?: "UNIT-01") }
            while (true) {
                delay(1_000L)
                wsServer.refreshNow()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        advertiser?.stop()
        server?.stop(500, 1_000)
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("elvano_billing", "Elvano Billing", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "elvano_billing").setContentTitle("Elvano Billing aktif")
                .setContentText("Server LAN berjalan di port 8080")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Elvano Billing aktif")
                .setContentText("Server LAN berjalan di port 8080")
                .setSmallIcon(android.R.drawable.stat_sys_upload_done).build()
        }
}
