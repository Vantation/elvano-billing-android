package id.elvano.billing.admin.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import id.elvano.billing.admin.local.dao.*
import id.elvano.billing.admin.local.entity.*

@Database(entities = [PairedUnitEntity::class, SessionTransactionEntity::class, PaymentLedgerEventEntity::class], version = 1, exportSchema = false)
@TypeConverters(AdminRoomConverters::class)
abstract class AdminBillingDatabase : RoomDatabase() {
    abstract fun pairedUnits(): PairedUnitDao
    abstract fun ledger(): AdminLedgerDao
    // Tambahkan Migration(1, 2) eksplisit saat skema berubah; jangan gunakan destructive migration.
}
