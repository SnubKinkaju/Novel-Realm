// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/interactor/
// SetMangaChapterFlags.kt.
// Modified for Novel Realm: manga renamed novel; the flags set on many novels at once in one ChapterFlags; the
// repository's failures propagate.
package com.novelrealm.mobile.core.data.novelchange

import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate

/** Every setting of a chapter list, as the default settings give them to many novels at once. */
data class ChapterFlags(
    val unreadFilter: Long,
    val downloadedFilter: Long,
    val bookmarkedFilter: Long,
    val sortingMode: Long,
    val sortingDirection: Long,
    val displayMode: Long,
) {
    fun toLong(): Long = 0L.setFlag(unreadFilter, Novel.CHAPTER_UNREAD_MASK)
        .setFlag(downloadedFilter, Novel.CHAPTER_DOWNLOADED_MASK)
        .setFlag(bookmarkedFilter, Novel.CHAPTER_BOOKMARKED_MASK)
        .setFlag(sortingMode, Novel.CHAPTER_SORTING_MASK)
        .setFlag(sortingDirection, Novel.CHAPTER_SORT_DIR_MASK)
        .setFlag(displayMode, Novel.CHAPTER_DISPLAY_MASK)
}

class SetNovelChapterFlags(private val novelRepository: NovelRepository) {

    suspend fun awaitSetDownloadedFilter(novel: Novel, flag: Long) =
        set(novel, novel.chapterFlags.setFlag(flag, Novel.CHAPTER_DOWNLOADED_MASK))

    suspend fun awaitSetUnreadFilter(novel: Novel, flag: Long) =
        set(novel, novel.chapterFlags.setFlag(flag, Novel.CHAPTER_UNREAD_MASK))

    suspend fun awaitSetBookmarkFilter(novel: Novel, flag: Long) =
        set(novel, novel.chapterFlags.setFlag(flag, Novel.CHAPTER_BOOKMARKED_MASK))

    suspend fun awaitSetDisplayMode(novel: Novel, flag: Long) =
        set(novel, novel.chapterFlags.setFlag(flag, Novel.CHAPTER_DISPLAY_MASK))

    /** The sort [flag], ascending; the same sort again flips its direction. */
    suspend fun awaitSetSortingModeOrFlipOrder(novel: Novel, flag: Long) {
        val flags = if (novel.sorting == flag) {
            val direction = if (novel.sortDescending()) Novel.CHAPTER_SORT_ASC else Novel.CHAPTER_SORT_DESC

            novel.chapterFlags.setFlag(direction, Novel.CHAPTER_SORT_DIR_MASK)
        } else {
            novel.chapterFlags.setFlag(flag, Novel.CHAPTER_SORTING_MASK)
                .setFlag(Novel.CHAPTER_SORT_ASC, Novel.CHAPTER_SORT_DIR_MASK)
        }

        set(novel, flags)
    }

    suspend fun awaitSetAllFlags(novelIds: List<Long>, flags: ChapterFlags) {
        val value = flags.toLong()

        novelRepository.updateAll(novelIds.map { NovelUpdate(it) { chapterFlags = value } })
    }

    private suspend fun set(novel: Novel, flags: Long) =
        novelRepository.update(NovelUpdate(novel.id) { chapterFlags = flags })
}

private fun Long.setFlag(flag: Long, mask: Long): Long = this and mask.inv() or (flag and mask)
