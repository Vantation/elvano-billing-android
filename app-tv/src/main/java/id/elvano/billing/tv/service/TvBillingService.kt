package id.elvano.billing.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import id.elvano.billing.core.network.NsdAdvertiser
import id.elvano.billing.tv.config.TvConfigStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class TvBillingService : Service() {
    private val controller: TvSessionController by inject()
    private val configStore: TvConfigStore by inject()
    private val advertiser: NsdAdvertiser by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(8080, notification())
        scope.launch {
            val config = configStore.get()
            controller.startServer()
            advertiser.start(config.unitId)
            while (isActive) {
                delay(1_000L)
                controller.refreshNow()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        advertiser.stop()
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
