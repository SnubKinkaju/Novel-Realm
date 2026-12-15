package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.PageResponseNovelResponse

// The generated models have no default values: these fill what a test does not look at.

fun novelResponse(id: Long, title: String = "Roman $id", author: String = "") = NovelResponse(
    author = author,
    coverImageUrl = null,
    createdAt = "",
    description = "",
    id = id,
    status = NovelStatus.ONGOING,
    title = title,
)

fun novelDetailResponse(id: Long, title: String = "Roman $id") = NovelDetailResponse(
    author = "",
    averageRating = 0.0,
    coverImageUrl = null,
    createdAt = "",
    description = "",
    editions = emptyList(),
    genres = emptyList(),
    id = id,
    ratingCount = 0,
    status = NovelStatus.ONGOING,
    title = title,
)

fun novelPage(vararg novels: NovelResponse, number: Int = 0, pages: Int = 1, total: Long = novels.size.toLong()) =
    PageResponseNovelResponse(
        content = novels.toList(),
        page = number,
        propertySize = novels.size,
        totalElements = total,
        totalPages = pages,
    )

fun chapterResponse(id: Long, novelId: Long, chapterNumber: Int, title: String = "") =
    ChapterResponse(
        chapterNumber = chapterNumber, id = id, novelId = novelId, title = title, createdAt = "2026-01-01T00:00:00Z",
        editionId = novelId, address = null, publishedAt = null,
    )

/** The detail of [chapter], with [content] as its text. */
fun chapterDetailResponse(chapter: ChapterResponse, content: String = "") = ChapterDetailResponse(
    chapterNumber = chapter.chapterNumber,
    content = content,
    createdAt = "",
    id = chapter.id,
    novelId = chapter.novelId,
    title = chapter.title,
)
