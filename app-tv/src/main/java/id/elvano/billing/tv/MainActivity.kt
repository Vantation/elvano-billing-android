package id.elvano.billing.tv

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import id.elvano.billing.tv.hdmi.HdmiInputController
import id.elvano.billing.tv.hdmi.HdmiSwitchCoordinator
import id.elvano.billing.tv.service.TvBillingService
import id.elvano.billing.tv.service.TvSessionController
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.ui.TvBillingRootScreen
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val controller: TvSessionController by inject()
    private val configStore: TvConfigStore by inject()
    private val hdmiInputController: HdmiInputController by inject()
    private val hdmiCoordinator: HdmiSwitchCoordinator by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            )
        ContextCompat.startForegroundService(this, Intent(this, TvBillingService::class.java))
        setContent { TvBillingRootScreen(controller, configStore, hdmiInputController, hdmiCoordinator) }
    }
}
