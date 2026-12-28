package id.elvano.billing.admin.service
import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
class SessionMonitorService : Service() {
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("session_warning", "Peringatan sesi", NotificationManager.IMPORTANCE_DEFAULT))
        startForeground(9001, notification("Pemantauan sesi Elvano aktif"))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    fun notifyWarning(unitId: String, minutes: Int) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(unitId.hashCode() + minutes, notification(unitId + " tersisa " + minutes + " menit"))
    }
    private fun notification(text: String): Notification = NotificationCompat.Builder(this, "session_warning")
        .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Elvano Billing").setContentText(text).setOngoing(true).build()
}
