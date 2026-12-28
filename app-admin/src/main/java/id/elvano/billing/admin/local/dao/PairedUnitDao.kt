package id.elvano.billing.admin.local.dao

import androidx.room.*
import id.elvano.billing.admin.local.entity.PairedUnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PairedUnitDao {
    @Query("SELECT * FROM paired_units ORDER BY sortOrder ASC, unitId ASC")
    fun observeAll(): Flow<List<PairedUnitEntity>>
    @Query("SELECT * FROM paired_units ORDER BY sortOrder ASC, unitId ASC")
    suspend fun getAll(): List<PairedUnitEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PairedUnitEntity)
    @Query("UPDATE paired_units SET ip = :ip, port = :port, lastSeenEpochMs = :lastSeenEpochMs WHERE unitId = :unitId")
    suspend fun updateEndpoint(unitId: String, ip: String, port: Int, lastSeenEpochMs: Long)
    @Query("DELETE FROM paired_units WHERE unitId = :unitId")
    suspend fun deleteById(unitId: String)
}
