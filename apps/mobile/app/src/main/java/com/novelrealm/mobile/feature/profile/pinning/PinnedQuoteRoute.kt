package com.novelrealm.mobile.feature.profile.pinning

import kotlinx.serialization.Serializable

@Serializable
data object PinnedQuoteRoute

data class PinnedQuoteNavigation(val onBack: () -> Unit)
