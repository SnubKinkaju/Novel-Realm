package com.novelrealm.mobile.feature.appearance.theme

import kotlinx.serialization.Serializable

@Serializable
data object AppearanceRoute

data class AppearanceNavigation(val onBack: () -> Unit)
