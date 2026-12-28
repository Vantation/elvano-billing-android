package id.elvano.billing.admin.service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
class WarningAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val unit = intent.getStringExtra("unitId") ?: return
        val minutes = intent.getIntExtra("minutes", 5)
        val notification = NotificationCompat.Builder(context, "session_warning")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Elvano Billing")
            .setContentText(unit + " tersisa " + minutes + " menit").setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(context).notify(unit.hashCode() + minutes, notification) }
    }
}
