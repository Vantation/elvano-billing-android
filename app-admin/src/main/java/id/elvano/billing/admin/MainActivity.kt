package id.elvano.billing.admin
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import id.elvano.billing.admin.service.SessionMonitorService
import id.elvano.billing.admin.ui.AdminApp
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.startForegroundService(this, Intent(this, SessionMonitorService::class.java))
        setContent { AdminApp(applicationContext) }
    }
}
