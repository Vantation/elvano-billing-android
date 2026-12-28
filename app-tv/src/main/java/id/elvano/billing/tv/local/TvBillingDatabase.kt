package id.elvano.billing.tv.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import id.elvano.billing.tv.local.dao.TvBillingDao
import id.elvano.billing.tv.local.entity.*

@Database(
    entities = [TvSessionCheckpointEntity::class, TvFinalizedSessionEntity::class, TvPaymentEventEntity::class, TvProcessedCommandEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(TvRoomConverters::class)
abstract class TvBillingDatabase : RoomDatabase() {
    abstract fun billingDao(): TvBillingDao
    // Tambahkan Migration(1, 2) eksplisit saat skema berubah; jangan hapus arsip dengan destructive migration.
}
