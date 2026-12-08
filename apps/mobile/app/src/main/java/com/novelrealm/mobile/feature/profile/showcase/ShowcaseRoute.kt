package com.novelrealm.mobile.feature.profile.showcase

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class ShowcaseRoute(val userId: Long) : NavKey

data class ShowcaseNavigation(val onBack: () -> Unit)
