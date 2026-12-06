package com.novelrealm.mobile.feature.reader.settings

import kotlinx.serialization.Serializable

@Serializable
data object ReaderSettingsRoute

/** [onBack] is null beside the list of the settings on a tablet, which has no way back. */
data class ReaderSettingsNavigation(val onBack: (() -> Unit)?)
