package dev.tvhome.remote.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class DiscoveredTv(
    val name: String,
    val host: String,
    val port: Int,
    val source: String,
)

class TvDiscovery(context: Context) {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _devices = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val devices: StateFlow<List<DiscoveredTv>> = _devices

    @Synchronized
    fun start() {
        if (discoveryListener != null) return
        multicastLock = wifi.createMulticastLock("viotv-mdns").apply {
            setReferenceCounted(false)
            acquire()
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String?) = Unit
            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val lostName = serviceInfo.serviceName
                _devices.update { current -> current.filterNot { it.name == lostName && it.source == "mdns" } }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                resolve(serviceInfo)
            }
        }
        discoveryListener = listener
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    @Synchronized
    fun stop() {
        discoveryListener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        discoveryListener = null
        multicastLock?.let { if (it.isHeld) it.release() }
        multicastLock = null
    }

    fun addManual(host: String, name: String = host): DiscoveredTv {
        val device = DiscoveredTv(name = name.ifBlank { host }, host = host.trim(), port = 6466, source = "manual")
        _devices.update { current ->
            (current.filterNot { it.host == device.host } + device).sortedBy { it.name.lowercase() }
        }
        return device
    }

    private fun resolve(serviceInfo: NsdServiceInfo) {
        val callback = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) = Unit
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val host = hostAddress(resolved) ?: return
                val device = DiscoveredTv(
                    name = resolved.serviceName ?: host,
                    host = host,
                    port = if (resolved.port > 0) resolved.port else 6466,
                    source = "mdns",
                )
                _devices.update { current ->
                    (current.filterNot { it.host == device.host } + device).sortedBy { it.name.lowercase() }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 34) {
            nsd.registerServiceInfoCallback(
                serviceInfo,
                appContext.mainExecutor,
                object : NsdManager.ServiceInfoCallback {
                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                        @Suppress("DEPRECATION")
                        nsd.resolveService(serviceInfo, callback)
                    }

                    override fun onServiceUpdated(updated: NsdServiceInfo) {
                        val host = hostAddress(updated) ?: return
                        val device = DiscoveredTv(
                            name = updated.serviceName ?: host,
                            host = host,
                            port = if (updated.port > 0) updated.port else 6466,
                            source = "mdns",
                        )
                        _devices.update { current ->
                            (current.filterNot { it.host == device.host } + device).sortedBy { it.name.lowercase() }
                        }
                    }

                    override fun onServiceLost() = Unit
                    override fun onServiceInfoCallbackUnregistered() = Unit
                },
            )
        } else {
            @Suppress("DEPRECATION")
            nsd.resolveService(serviceInfo, callback)
        }
    }

    private fun hostAddress(info: NsdServiceInfo): String? {
        return if (Build.VERSION.SDK_INT >= 34) {
            info.hostAddresses.firstOrNull()?.hostAddress
        } else {
            @Suppress("DEPRECATION")
            info.host?.hostAddress
        }
    }

    companion object {
        const val SERVICE_TYPE = "_androidtvremote2._tcp."
    }
}
