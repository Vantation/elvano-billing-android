package id.elvano.billing.tv.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tv_processed_commands")
data class TvProcessedCommandEntity(
    @PrimaryKey val commandId: String,
    val responseJson: String,
    val createdAtEpochMs: Long
)
