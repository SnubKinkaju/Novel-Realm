package com.novelrealm.mobile.feature.explore.catalog

import kotlinx.serialization.Serializable

@Serializable
data object ExploreRoute

data class ExploreNavigation(val onOpenNovel: (Long) -> Unit)
