package com.novelrealm.mobile.feature.messages.settings

import kotlinx.serialization.Serializable

@Serializable
data object MessageSettingsRoute

data class MessageSettingsNavigation(val onBack: () -> Unit)
