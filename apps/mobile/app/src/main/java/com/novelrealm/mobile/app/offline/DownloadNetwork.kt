// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.app.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.novelrealm.mobile.core.data.download.DownloadWait

private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "::1")

/**
 * What the network lets the queue do, as the check of Mihon's DownloadWorker: nothing without a validated connection,
 * nothing but Wi-Fi when the settings ask for it.
 */
class DownloadNetwork(context: Context, private val apiHost: String?) {

    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    /**
     * Null when the queue may download. An API on the device's loopback is reached through `adb reverse`, over the
     * cable: no network of the phone carries the chapters, so none can hold them back.
     */
    fun issue(wifiOnly: Boolean): DownloadWait? {
        if (apiHost in LOOPBACK_HOSTS) return null

        val capabilities = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
        val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        return when {
            !online -> DownloadWait.NO_NETWORK
            wifiOnly && !wifi -> DownloadWait.NO_WIFI
            else -> null
        }
    }
}
