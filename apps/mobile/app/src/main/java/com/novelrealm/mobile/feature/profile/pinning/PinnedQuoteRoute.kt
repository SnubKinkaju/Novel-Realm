package com.novelrealm.mobile.feature.profile.pinning

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object PinnedQuoteRoute : NavKey

data class PinnedQuoteNavigation(val onBack: () -> Unit)
