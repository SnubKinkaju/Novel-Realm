package com.novelrealm.mobile.feature.profile.showcase

import kotlinx.serialization.Serializable

@Serializable
data class ShowcaseRoute(val userId: Long)

data class ShowcaseNavigation(val onBack: () -> Unit)
