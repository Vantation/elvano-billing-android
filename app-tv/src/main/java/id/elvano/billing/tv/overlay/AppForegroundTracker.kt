package id.elvano.billing.tv.overlay

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppForegroundTracker : Application.ActivityLifecycleCallbacks {
    private val started = AtomicInteger(0)
    private val foreground = MutableStateFlow(false)
    private val setup = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = foreground.asStateFlow()
    val isSetupOpen: StateFlow<Boolean> = setup.asStateFlow()

    fun setSetupOpen(open: Boolean) { setup.value = open }

    override fun onActivityStarted(activity: Activity) { foreground.value = started.incrementAndGet() > 0 }
    override fun onActivityStopped(activity: Activity) {
        val count = started.updateAndGet { (it - 1).coerceAtLeast(0) }
        foreground.value = count > 0
        if (count == 0) setup.value = false
    }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
