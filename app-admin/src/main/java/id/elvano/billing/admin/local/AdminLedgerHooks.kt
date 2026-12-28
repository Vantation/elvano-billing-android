package id.elvano.billing.admin.local

import id.elvano.billing.protocol.message.WsMessage
import id.elvano.billing.protocol.model.PaymentMethod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class AdminLedgerHooks(
    private val repository: AdminLedgerRepository,
    private val clientId: String,
    private val nowEpochMs: () -> Long
) {
    fun observeFinalizedSnapshots(scope: CoroutineScope, snapshots: Flow<WsMessage.StateSnapshot>): Job =
        scope.launch {
            snapshots.collect { snapshot ->
                if (snapshot.snapshot.finalized) {
                    repository.archiveFinalizedSnapshot(snapshot, clientId, nowEpochMs())
                }
            }
        }

    suspend fun onPaymentMethodCommandAcknowledged(
        sessionId: String,
        method: PaymentMethod,
        source: String = "ADMIN_MANUAL",
        idempotencyKey: String
    ) {
        repository.updatePaymentMethod(sessionId, method, source, clientId, nowEpochMs(), idempotencyKey = idempotencyKey)
    }
}
