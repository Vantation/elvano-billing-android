package id.elvano.billing.admin.network
import android.content.Context
import id.elvano.billing.core.network.NsdDiscoveryClient
class AdminDiscovery(context: Context) {
    private val discovery = NsdDiscoveryClient(context)
    fun start(onFound: (NsdDiscoveryClient.DiscoveredService) -> Unit, onError: (Int) -> Unit = {}) = discovery.start(onFound, onError)
    fun stop() = discovery.stop()
}
