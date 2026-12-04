package com.novelrealm.mobile.data.remote.dto.library

import kotlinx.serialization.Serializable

@Serializable
data class ChapterFavoriteDto(
    val chapterId: Long,
    val novelId: Long,
    val chapterNumber: Int = 0,
    val title: String? = null,
    val favoritedAt: String? = null,
)
