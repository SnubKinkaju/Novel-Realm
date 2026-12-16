package com.novelrealm.mobile.feature.settings.cleardatabase

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object ClearDatabaseRoute : NavKey

data class ClearDatabaseNavigation(val onBack: () -> Unit)
