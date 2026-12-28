package id.elvano.billing.admin.network

import id.elvano.billing.protocol.model.ConsoleType

data class PairedUnitConfig(
    val unitId: String,
    val unitName: String,
    val consoleType: ConsoleType,
    val ip: String,
    val port: Int = 8080,
    val deviceSecret: String,
    val sortOrder: Int = 0,
    val lastSeenEpochMs: Long? = null
)
