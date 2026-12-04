package com.novelrealm.mobile.feature.novel.detail

import kotlinx.serialization.Serializable

@Serializable
data class NovelDetailRoute(val novelId: Long)

data class NovelDetailNavigation(
    val onBack: () -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    val onOpenReviews: (novelId: Long) -> Unit,
)
