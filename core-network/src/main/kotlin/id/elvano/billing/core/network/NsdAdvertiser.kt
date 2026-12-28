package id.elvano.billing.core.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import id.elvano.billing.protocol.ProtocolConfig

class NsdAdvertiser(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var listener: NsdManager.RegistrationListener? = null

    @Synchronized
    fun start(unitId: String, port: Int = ProtocolConfig.DEFAULT_PORT) {
        stop()
        val info = NsdServiceInfo().apply {
            serviceName = "Elvano-$unitId"
            serviceType = ProtocolConfig.NSD_SERVICE_TYPE
            setPort(port)
            setAttribute("unit", unitId.take(16))
            setAttribute("protocol", ProtocolConfig.VERSION.toString())
        }
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        listener = registration
        manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration)
    }

    @Synchronized
    fun stop() {
        listener?.let { runCatching { manager.unregisterService(it) } }
        listener = null
    }
}
