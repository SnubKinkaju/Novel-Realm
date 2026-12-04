package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.model.ChapterFavoriteResponse
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse

const val READ_AT = "2026-01-01T08:30:00Z"

fun chapterProgress(chapterId: Long, read: Boolean = false, scrollPosition: Int = 0): ChapterProgressResponse =
    ChapterProgressResponse(chapterId = chapterId, read = read, readAt = READ_AT, scrollPosition = scrollPosition)

fun chapterFavorite(chapterId: Long, novelId: Long): ChapterFavoriteResponse = ChapterFavoriteResponse(
    chapterId = chapterId,
    chapterNumber = 1,
    favoritedAt = READ_AT,
    novelId = novelId,
    title = "Chapitre $chapterId",
)

fun historyEntry(
    chapterId: Long,
    novelId: Long,
    read: Boolean = false,
    scrollPosition: Int = 0,
): HistoryEntryResponse = HistoryEntryResponse(
    chapterId = chapterId,
    chapterNumber = 1,
    chapterTitle = "Chapitre $chapterId",
    novelCoverImageUrl = null,
    novelId = novelId,
    novelTitle = "Roman $novelId",
    read = read,
    readAt = READ_AT,
    scrollPosition = scrollPosition,
)

/** Page [number] of [totalPages], counted from 0. */
fun historyPage(entries: List<HistoryEntryResponse>, number: Int = 0, totalPages: Int = 1) =
    PageResponseHistoryEntryResponse(
        content = entries,
        page = number,
        propertySize = entries.size,
        totalElements = entries.size.toLong(),
        totalPages = totalPages,
    )
