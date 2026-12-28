package id.elvano.billing.admin.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.admin.network.PairedUnitConfig

@Entity(tableName = "paired_units")
data class PairedUnitEntity(
    @PrimaryKey val unitId: String,
    val unitName: String,
    val consoleType: ConsoleType,
    val ip: String,
    val port: Int,
    val deviceSecret: String,
    val sortOrder: Int,
    val lastSeenEpochMs: Long?
) {
    fun toConfig() = PairedUnitConfig(unitId, unitName, consoleType, ip, port, deviceSecret, sortOrder, lastSeenEpochMs)
    companion object {
        fun from(config: PairedUnitConfig) = PairedUnitEntity(config.unitId, config.unitName, config.consoleType, config.ip, config.port, config.deviceSecret, config.sortOrder, config.lastSeenEpochMs)
    }
}
