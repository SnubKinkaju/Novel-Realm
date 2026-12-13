package com.novelrealm.mobile.feature.appearance.theme

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object AppearanceRoute : NavKey

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
data class AppearanceNavigation(val onBack: (() -> Unit)?, val onLanguage: (() -> Unit)? = null)
