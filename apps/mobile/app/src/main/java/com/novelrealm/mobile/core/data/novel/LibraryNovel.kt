// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/library/model/LibraryManga.kt and the
// mapLibraryManga of data/src/main/java/tachiyomi/data/manga/MangaMapper.kt.
// Modified for Novel Realm: manga renamed novel; the view sums the read and bookmarked chapters as integers.
package com.novelrealm.mobile.core.data.novel

import com.novelrealm.mobile.core.database.LibraryView
import kotlin.time.Instant

data class LibraryNovel(
    val novel: Novel,
    val categories: List<Long>,
    val totalChapters: Long,
    val readCount: Long,
    val bookmarkCount: Long,
    val latestUpload: Instant?,
    val chapterFetchedAt: Instant?,
    val lastRead: Instant?,
) {
    val id: Long = novel.id

    val unreadCount: Long get() = totalChapters - readCount

    val hasBookmarks: Boolean get() = bookmarkCount > 0

    val hasStarted: Boolean = readCount > 0
}

internal fun LibraryView.toLibraryNovel(): LibraryNovel = LibraryNovel(
    novel = toNovel(),
    categories = categories.split(",").map { it.toLong() },
    totalChapters = totalCount,
    readCount = readCount,
    bookmarkCount = bookmarkCount,
    latestUpload = latestUpload,
    chapterFetchedAt = chapterFetchedAt,
    lastRead = lastRead,
)
