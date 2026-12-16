// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, networkIssue of app/src/main/java/eu/kanade/tachiyomi/data/download/
// DownloadWorker.kt and activeNetworkState of app/src/main/java/eu/kanade/tachiyomi/util/system/
// NetworkExtensions.kt.
// Modified for Novel Realm: the issue is a value the queue screen and the notifier word; Ethernet counts as Wi-Fi.
package com.novelrealm.mobile.core.data.download.work

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.novelrealm.mobile.core.data.download.queue.DownloadWarning

/** What the network of the device lets the downloader do, as the check of Mihon's DownloadWorker. */
fun interface DownloadNetwork {
    /** Null when the downloader may download; else why it may not. */
    fun issue(wifiOnly: Boolean): DownloadWarning?
}

/** The network of the device, as Android tells it. */
class AndroidDownloadNetwork(context: Context) : DownloadNetwork {

    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun issue(wifiOnly: Boolean): DownloadWarning? {
        val capabilities = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
        val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        return when {
            !online -> DownloadWarning.NO_NETWORK
            wifiOnly && !wifi -> DownloadWarning.NO_WIFI
            else -> null
        }
    }
}
