package tools.senko.opencord.manager

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether the device has a usable internet connection, so reconnects wait for one */
interface NetworkMonitor {
    val available: StateFlow<Boolean>
}

class NetworkMonitorImpl(context: Context) : NetworkMonitor {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val _available = MutableStateFlow(isConnected(connectivity.activeNetwork))
    override val available = _available.asStateFlow()

    init {
        // The default network is the one sockets use; when it changes, this reports the new one
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _available.value = true
            }

            override fun onLost(network: Network) {
                _available.value = isConnected(connectivity.activeNetwork)
            }
        })
    }

    private fun isConnected(network: Network?): Boolean {
        val caps = network?.let { connectivity.getNetworkCapabilities(it) } ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
