package id.elvano.billing.admin

import android.app.Application
import androidx.room.Room
import id.elvano.billing.admin.local.AdminBillingDatabase
import id.elvano.billing.admin.local.AdminLedgerRepository
import id.elvano.billing.admin.local.AdminPrefsStore
import id.elvano.billing.admin.local.DataStoreAdminPrefsStore
import id.elvano.billing.admin.local.RoomAdminLedgerRepository
import id.elvano.billing.admin.local.dao.PairedUnitDao
import id.elvano.billing.admin.network.AdminConnectionManager
import id.elvano.billing.core.network.NsdDiscoveryClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class ElvanoAdminApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ElvanoAdminApp)
            modules(module {
                single {
                    Room.databaseBuilder(
                        androidContext(),
                        AdminBillingDatabase::class.java,
                        "elvano_admin_billing.db"
                    ).build()
                }
                single<PairedUnitDao> { get<AdminBillingDatabase>().pairedUnits() }
                single<AdminPrefsStore> { DataStoreAdminPrefsStore(androidContext()) }
                single<AdminLedgerRepository> { RoomAdminLedgerRepository(get()) }
                single { NsdDiscoveryClient(androidContext()) }
                single { AdminConnectionManager(get(), get(), get()) }
            })
        }
    }
}
