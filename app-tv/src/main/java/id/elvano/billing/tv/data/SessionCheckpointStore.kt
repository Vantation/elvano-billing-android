package id.elvano.billing.tv.data

import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.elvano.billing.protocol.ProtocolConfig
import id.elvano.billing.protocol.model.SessionState
import id.elvano.billing.protocol.model.SessionStatus
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

private val Context.checkpointStore by preferencesDataStore(name = "tv_checkpoint")

class SessionCheckpointStore(private val context: Context) {
    private val sessionKey = stringPreferencesKey("session_json")
    private val bootKey = longPreferencesKey("boot_count")

    suspend fun load(): Pair<SessionState?, Boolean> {
        val prefs = context.checkpointStore.data.first()
        val oldBoot = prefs[bootKey]
        val currentBoot = Settings.Global.getLong(context.contentResolver, "boot_count", 0L)
        val session = prefs[sessionKey]?.let { runCatching { ProtocolConfig.json.decodeFromString<SessionState>(it) }.getOrNull() }
        val changed = oldBoot != null && oldBoot != currentBoot
        val recovered = if (changed && session != null && session.status in setOf(SessionStatus.RUNNING, SessionStatus.WARNING)) {
            session.copy(status = SessionStatus.PAUSED_RECOVERY, lastResumedAtElapsedRealtimeMs = null, revision = session.revision + 1L)
        } else session
        context.checkpointStore.edit {
            it[bootKey] = currentBoot
            if (recovered != null) it[sessionKey] = ProtocolConfig.json.encodeToString(recovered)
        }
        return recovered to changed
    }

    suspend fun save(state: SessionState) {
        val boot = Settings.Global.getLong(context.contentResolver, Settings.Global.BOOT_COUNT, 0L)
        context.checkpointStore.edit {
            it[sessionKey] = ProtocolConfig.json.encodeToString(state)
            it[bootKey] = boot
        }
    }
}
