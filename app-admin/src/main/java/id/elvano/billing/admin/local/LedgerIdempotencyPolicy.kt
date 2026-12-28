package id.elvano.billing.admin.local

import id.elvano.billing.protocol.model.PaymentMethod

object LedgerIdempotencyPolicy {
    fun initialSnapshotKey(sessionId: String, method: PaymentMethod): String =
        "SNAPSHOT_INIT:$sessionId:${method.name}"

    fun snapshotUpdateKey(sessionId: String, revision: Long, method: PaymentMethod): String =
        "SNAPSHOT_UPD:$sessionId:$revision:${method.name}"

    fun shouldAppend(previous: PaymentMethod?, next: PaymentMethod): Boolean = previous != next
}
