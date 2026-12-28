package id.elvano.billing.tv.data

import id.elvano.billing.protocol.model.SessionState

interface TvStateCheckpointStore {
    suspend fun load(unitId: String): SessionState?
    suspend fun save(state: SessionState)
}
