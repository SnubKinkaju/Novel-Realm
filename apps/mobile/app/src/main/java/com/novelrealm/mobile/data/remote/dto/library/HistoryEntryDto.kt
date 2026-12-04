package com.novelrealm.mobile.data.remote.dto.library

import kotlinx.serialization.Serializable

@Serializable
data class HistoryEntryDto(
    val chapterId: Long,
    val chapterNumber: Int,
    val chapterTitle: String? = null,
    val novelId: Long,
    val novelTitle: String = "",
    val novelCoverImageUrl: String? = null,
    val read: Boolean = false,
    val scrollPosition: Int = 0,
    val readAt: String? = null,
)
