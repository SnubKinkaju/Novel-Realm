package com.novelrealm.mobile.feature.reader.settings

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object ReaderSettingsRoute : NavKey

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
data class ReaderSettingsNavigation(val onBack: (() -> Unit)?)
