package id.elvano.billing.admin.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val eventId: String,
    val unitId: String,
    val sessionId: String,
    val parentSessionId: String?,
    val eventType: String,
    val occurredAtEpochMs: Long,
    val amountRupiah: Long,
    val paymentMethod: String,
    val detail: String
)
@Dao interface TransactionDao {
    @Insert suspend fun append(event: TransactionEntity)
    @Query("SELECT * FROM transactions WHERE occurredAtEpochMs >= :start AND occurredAtEpochMs < :end ORDER BY occurredAtEpochMs DESC")
    fun daily(start: Long, end: Long): Flow<List<TransactionEntity>>
}
@Database(entities = [TransactionEntity::class], version = 1, exportSchema = false)
abstract class TransactionDatabase : RoomDatabase() { abstract fun transactions(): TransactionDao }
