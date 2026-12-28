package id.elvano.billing.admin.local

data class AdminPreferences(
    val pinSaltHex: String = "",
    val pinHashHex: String = "",
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilEpochMs: Long = 0L,
    val adminClientId: String = "ADMIN-HP-01",
    val adminClientName: String = "HP Kasir Utama",
    val defaultHourlyRatePs3Idr: Long = 5_000L,
    val defaultHourlyRatePs4Idr: Long = 8_000L,
    val defaultOpenBillingMaxMinutes: Int = 360,
    val warningMinutes: Int = 5
)

interface AdminPrefsStore {
    suspend fun read(): AdminPreferences
    suspend fun write(preferences: AdminPreferences)
}
