package com.novelrealm.mobile.core.designsystem.connectivity

import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect

private object NetworkAvailability {
    var online by mutableStateOf(true)
        private set
    private var readers = 0
    private var service: ConnectivityManager? = null
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()

        // The service may still name the lost network as the active one while it tells it is lost.
        override fun onLost(network: Network) = refresh(lost = network)
    }

    fun start(manager: ConnectivityManager) {
        if (readers++ == 0) {
            service = manager
            manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
            refresh()
        }
    }

    fun stop() {
        if (--readers == 0) {
            service?.unregisterNetworkCallback(callback)
            service = null
        }
    }

    private fun refresh(lost: Network? = null) {
        service?.let { online = it.activeNetwork.let { active -> active != null && active != lost } }
    }
}

@Composable
internal fun networkAvailable(): Boolean {
    val manager = LocalContext.current.applicationContext.getSystemService(ConnectivityManager::class.java)
        ?: return true
    LifecycleStartEffect(manager) {
        NetworkAvailability.start(manager)
        onStopOrDispose { NetworkAvailability.stop() }
    }

    return NetworkAvailability.online
}
