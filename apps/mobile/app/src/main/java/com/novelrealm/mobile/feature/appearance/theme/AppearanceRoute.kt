package com.novelrealm.mobile.feature.appearance.theme

import kotlinx.serialization.Serializable

@Serializable
data object AppearanceRoute

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
data class AppearanceNavigation(val onBack: (() -> Unit)?)
