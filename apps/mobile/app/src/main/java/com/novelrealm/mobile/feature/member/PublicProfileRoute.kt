package com.novelrealm.mobile.feature.member

import kotlinx.serialization.Serializable

@Serializable
data class PublicProfileRoute(val userId: Long)

data class PublicProfileNavigation(val onBack: () -> Unit)
