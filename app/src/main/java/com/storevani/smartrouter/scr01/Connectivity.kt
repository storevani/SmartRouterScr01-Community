package com.storevani.smartrouter.scr01

import android.content.Context
import android.net.*
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.MutableStateFlow

// Never treat a Wi-Fi network or the NetBird tunnel as the cellular uplink.
internal object Cellular {
    val request: NetworkRequest get() = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()
    val changes = MutableStateFlow(Link.UNKNOWN)
    var state by mutableStateOf(Link.UNKNOWN)
        private set
    private var registered = false
    private val links = mutableMapOf<Network, Link>()
    val timeline = LinkTimeline()
    fun validatedNetwork() = links.entries.firstOrNull { it.value == Link.ONLINE }?.key
    private fun publish() {
        val value = listOf(Link.ONLINE,Link.CAPTIVE,Link.WAITING).firstOrNull { it in links.values }
            ?: Link.ABSENT
        if (value != state) {
            state = value
            changes.value = value
            timeline.add(android.os.SystemClock.elapsedRealtime(),value)
            HealthLog.event(value.description,LogGroup.NETWORK)
        }
    }
    private val listener = object: ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            links[network] = linkState(true,caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))
            publish()
        }
        override fun onLost(network: Network) {
            links.remove(network)
            publish()
        }
    }
    fun attach(context: Context) {
        if (registered) return
        RouterJournal.attach(context)
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        runCatching {
            cm.registerNetworkCallback(request,listener,Handler(Looper.getMainLooper()))
            registered = true
            // Do not manufacture a loss event before Android sends the initial callbacks.
            Handler(Looper.getMainLooper()).postDelayed({ if (state==Link.UNKNOWN) publish() }, 2500)
        }.onFailure { HealthLog.event("Không đọc được kết nối SIM") }
    }
}
