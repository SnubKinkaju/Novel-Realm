package com.novelrealm.mobile.feature.settings.downloads

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object DownloadSettingsRoute : NavKey

/** [onBack] is null beside the list of the settings on a tablet; [onOpenQueue] opens the download queue. */
data class DownloadSettingsNavigation(val onBack: (() -> Unit)?, val onOpenQueue: () -> Unit)
