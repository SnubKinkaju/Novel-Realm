package com.novelrealm.mobile.data.remote.dto.library

import kotlinx.serialization.Serializable

/** [scrollPosition] is where to resume the chapter, as a percentage from 0 to 100. */
@Serializable
data class ChapterProgressDto(
    val chapterId: Long,
    val read: Boolean = false,
    val scrollPosition: Int = 0,
    val readAt: String? = null,
)

/** The chapters read out of the total of a novel, for its unread badge. */
@Serializable
data class NovelProgressSummaryDto(
    val novelId: Long,
    val totalChapters: Long = 0,
    val readChapters: Long = 0,
)

@Serializable
data class MarkChapterReadRequestDto(
    val read: Boolean,
)

@Serializable
data class BatchMarkChaptersReadRequestDto(
    val chapterIds: List<Long>,
    val read: Boolean,
)

/** [percent] is where to resume the chapter, from 0 to 100. */
@Serializable
data class SaveChapterPositionRequestDto(
    val percent: Int,
)
