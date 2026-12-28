package id.elvano.billing.tv

import android.app.Application
import id.elvano.billing.tv.overlay.AppForegroundTracker

class ElvanoTvApp : Application() {
    lateinit var foregroundTracker: AppForegroundTracker
        private set

    override fun onCreate() {
        super.onCreate()
        foregroundTracker = AppForegroundTracker()
        registerActivityLifecycleCallbacks(foregroundTracker)
    }
}
