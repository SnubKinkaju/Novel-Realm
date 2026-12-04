package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.ReadingStatus

const val FIXTURE_INSTANT = "2026-01-01T00:00:00Z"

/** A novel with only what the library tests look at: its id and title. */
fun followedNovel(id: Long, title: String = "Roman $id"): NovelResponse = NovelResponse(
    author = "",
    coverImageUrl = null,
    createdAt = FIXTURE_INSTANT,
    description = "",
    id = id,
    status = NovelStatus.ONGOING,
    title = title,
)

fun libraryEntry(novel: NovelResponse, status: ReadingStatus = ReadingStatus.PLAN_TO_READ): LibraryEntryResponse =
    LibraryEntryResponse(addedAt = FIXTURE_INSTANT, novel = novel, status = status)

fun shelf(id: Long, name: String, novels: List<NovelResponse> = emptyList()): CategoryDetailResponse =
    CategoryDetailResponse(id = id, name = name, novels = novels)
