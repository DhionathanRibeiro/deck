package com.dhionathan.deck.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentLinkedQueue

data class Found(val name: String, val host: String, val port: Int)

/** Procura PCs com o DECK aberto na rede local (_deck._tcp). */
class Discovery(context: Context) {
    val found = MutableStateFlow<List<Found>>(emptyList())

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var lock: WifiManager.MulticastLock? = null
    private var listener: NsdManager.DiscoveryListener? = null
    private val queue = ConcurrentLinkedQueue<NsdServiceInfo>()
    @Volatile private var resolving = false

    fun start() {
        if (listener != null) return
        lock = wifi.createMulticastLock("deck").apply { setReferenceCounted(false); acquire() }
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { listener = null }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) { queue.add(info); resolveNext() }
            override fun onServiceLost(info: NsdServiceInfo) {
                found.value = found.value.filterNot { it.name == clean(info.serviceName) }
            }
        }
        listener = l
        try { nsd.discoverServices("_deck._tcp.", NsdManager.PROTOCOL_DNS_SD, l) } catch (_: Exception) { listener = null }
    }

    fun stop() {
        listener?.let { try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {} }
        listener = null
        lock?.let { if (it.isHeld) it.release() }
        lock = null
    }

    private fun clean(n: String) = n.removePrefix("DECK ")

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving) return
        val info = queue.poll() ?: return
        resolving = true
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) { resolving = false; resolveNext() }
                override fun onServiceResolved(si: NsdServiceInfo) {
                    val host = si.host?.hostAddress
                    if (host != null && !host.contains(':')) {
                        val f = Found(clean(si.serviceName), host, si.port)
                        found.value = found.value.filterNot { it.name == f.name } + f
                    }
                    resolving = false; resolveNext()
                }
            })
        } catch (_: Exception) { resolving = false }
    }
}
