package com.novelrealm.mobile.feature.appearance.language

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object AppLanguageRoute : NavKey

data class AppLanguageNavigation(val onBack: () -> Unit)
