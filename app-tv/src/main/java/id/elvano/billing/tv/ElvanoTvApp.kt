package id.elvano.billing.tv

import android.app.Application
import androidx.room.Room
import id.elvano.billing.core.network.NsdAdvertiser
import id.elvano.billing.tv.config.DataStoreTvConfigStore
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.hdmi.AndroidHdmiInputController
import id.elvano.billing.tv.hdmi.HdmiInputController
import id.elvano.billing.tv.hdmi.HdmiSwitchCoordinator
import id.elvano.billing.tv.local.RoomTvStateCheckpointStore
import id.elvano.billing.tv.local.TvBillingDatabase
import id.elvano.billing.tv.overlay.AppForegroundTracker
import id.elvano.billing.tv.overlay.HdmiOverlayController
import id.elvano.billing.tv.service.TvSessionController
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class ElvanoTvApp : Application() {
    lateinit var foregroundTracker: AppForegroundTracker
        private set

    override fun onCreate() {
        super.onCreate()
        foregroundTracker = AppForegroundTracker()
        registerActivityLifecycleCallbacks(foregroundTracker)
        startKoin {
            androidContext(this@ElvanoTvApp)
            modules(module {
                single { Room.databaseBuilder(androidContext(), TvBillingDatabase::class.java, "elvano_tv_billing.db").build() }
                single<TvConfigStore> { DataStoreTvConfigStore(androidContext()) }
                single {
                    RoomTvStateCheckpointStore(
                        get(),
                        { android.os.SystemClock.elapsedRealtime() },
                        { System.currentTimeMillis() },
                        {
                            android.provider.Settings.Global.getLong(
                                androidContext().contentResolver,
                                android.provider.Settings.Global.BOOT_COUNT,
                                0L
                            )
                        }
                    )
                }
                single<HdmiInputController> { AndroidHdmiInputController(androidContext()) }
                single { HdmiSwitchCoordinator(get()) }
                single { HdmiOverlayController(androidContext()) }
                single { TvSessionController(get(), get(), get()) }
                single { NsdAdvertiser(androidContext()) }
            })
        }
    }
}
