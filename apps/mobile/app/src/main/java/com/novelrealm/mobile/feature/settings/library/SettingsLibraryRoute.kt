package com.novelrealm.mobile.feature.settings.library

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object SettingsLibraryRoute : NavKey

/** Where the library's settings lead: back, null beside the list of the settings on a tablet, and the categories. */
data class SettingsLibraryNavigation(val onBack: (() -> Unit)?, val onEditCategories: () -> Unit)
