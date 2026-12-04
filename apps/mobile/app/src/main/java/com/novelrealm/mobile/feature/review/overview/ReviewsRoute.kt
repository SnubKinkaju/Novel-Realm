package com.novelrealm.mobile.feature.review.overview

import kotlinx.serialization.Serializable

@Serializable
data class ReviewsRoute(val novelId: Long)

data class ReviewsNavigation(val onBack: () -> Unit)
