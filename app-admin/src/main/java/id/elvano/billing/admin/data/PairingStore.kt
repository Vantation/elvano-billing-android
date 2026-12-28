package id.elvano.billing.admin.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.pairingStore by preferencesDataStore("unit_pairings")
class PairingStore(private val context: Context) {
    suspend fun save(unitId: String, host: String, port: Int = 8080) {
        require(unitId.matches(Regex("UNIT-0[1-6]")) && port in 1..65535)
        context.pairingStore.edit { it[stringPreferencesKey(unitId)] = "$host:$port" }
    }
    suspend fun all(): Map<String, String> {
        val prefs = context.pairingStore.data.first()
        return (1..6).mapNotNull { n -> "UNIT-%02d".format(n).let { id -> prefs[stringPreferencesKey(id)]?.let { id to it } } }.toMap()
    }
}
