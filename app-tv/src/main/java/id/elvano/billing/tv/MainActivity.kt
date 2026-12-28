package id.elvano.billing.tv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import id.elvano.billing.tv.service.TvBillingService
import id.elvano.billing.tv.ui.BillingScreens

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.startForegroundService(this, Intent(this, TvBillingService::class.java))
        setContent { BillingScreens() }
    }
}
