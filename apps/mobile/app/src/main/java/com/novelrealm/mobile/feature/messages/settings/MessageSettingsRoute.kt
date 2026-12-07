package com.novelrealm.mobile.feature.messages.settings

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object MessageSettingsRoute : NavKey

data class MessageSettingsNavigation(val onBack: () -> Unit)
