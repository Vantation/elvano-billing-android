package id.elvano.billing.tv

import android.app.Application
import androidx.room.Room
import id.elvano.billing.protocol.engine.SessionStateMachine
import id.elvano.billing.tv.config.DataStoreTvConfigStore
import id.elvano.billing.tv.config.TvConfigStore
import id.elvano.billing.tv.local.RoomTvStateCheckpointStore
import id.elvano.billing.tv.local.TvBillingDatabase
import id.elvano.billing.tv.service.TvSessionController
import id.elvano.billing.core.network.NsdAdvertiser
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class ElvanoTvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ElvanoTvApp)
            modules(module {
                single { Room.databaseBuilder(androidContext(), TvBillingDatabase::class.java, "elvano_tv_billing.db").build() }
                single<TvConfigStore> { DataStoreTvConfigStore(androidContext()) }
                single { RoomTvStateCheckpointStore(get(), { android.os.SystemClock.elapsedRealtime() }, { System.currentTimeMillis() },
                    { android.provider.Settings.Global.getLong(androidContext().contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0L) }) }
                single { SessionStateMachine("UNIT-01") }
                single { TvSessionController(get(), get(), get()) }
                single { NsdAdvertiser(androidContext()) }
            })
        }
    }
}
