package id.elvano.billing.core.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import id.elvano.billing.protocol.ProtocolConfig

class NsdDiscoveryClient(context: Context) {
    data class DiscoveredService(val name: String, val host: String, val port: Int, val unitId: String?)

    private val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun start(onFound: (DiscoveredService) -> Unit, onFailure: (Int) -> Unit = {}) {
        stop()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.trimEnd('.') != ProtocolConfig.NSD_SERVICE_TYPE.trimEnd('.')) return
                manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val host = info.host?.hostAddress ?: return
                        if (LocalSubnetValidator.isAllowed(host)) {
                            onFound(DiscoveredService(info.serviceName, host, info.port, info.attributes["unit"]?.toString(Charsets.UTF_8)))
                        }
                    }
                })
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { onFailure(errorCode); stop() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { onFailure(errorCode); stop() }
        }
        discoveryListener = listener
        manager.discoverServices(ProtocolConfig.NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    fun stop() {
        discoveryListener?.let { runCatching { manager.stopServiceDiscovery(it) } }
        discoveryListener = null
    }
}
