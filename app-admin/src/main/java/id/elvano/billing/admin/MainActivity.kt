package id.elvano.billing.admin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import id.elvano.billing.admin.network.AdminConnectionManager
import id.elvano.billing.admin.service.SessionMonitorService
import id.elvano.billing.admin.ui.AdminApp
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val connectionManager: AdminConnectionManager by inject()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectionManager.start()
        ContextCompat.startForegroundService(this, Intent(this, SessionMonitorService::class.java))
        setContent { AdminApp() }
    }
}
