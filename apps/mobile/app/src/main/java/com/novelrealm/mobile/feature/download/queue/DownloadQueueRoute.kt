package com.novelrealm.mobile.feature.download.queue

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object DownloadQueueRoute : NavKey

/** [onSettings] opens the download settings, where the queue's wait for Wi-Fi is lifted. */
data class DownloadQueueNavigation(val onBack: () -> Unit, val onSettings: () -> Unit = {})
