package com.novelrealm.mobile.feature.reader.settings

import kotlinx.serialization.Serializable

@Serializable
data object ReaderSettingsRoute

data class ReaderSettingsNavigation(val onBack: () -> Unit)
