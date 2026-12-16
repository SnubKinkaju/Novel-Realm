// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/chapter/interactor/
// SetMangaDefaultChapterFlags.kt.
// Modified for Novel Realm: manga renamed novel; all the library's novels set in one transaction.
package com.novelrealm.mobile.core.data.novelchange

import com.novelrealm.mobile.core.data.novel.LibraryRepository
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.preference.library.LibraryPreferences

class SetNovelDefaultChapterFlags(
    private val libraryPreferences: LibraryPreferences,
    private val setNovelChapterFlags: SetNovelChapterFlags,
    private val libraryRepository: LibraryRepository,
) {

    suspend fun await(novel: Novel) = setDefaultFlags(listOf(novel.id))

    suspend fun awaitAll() = setDefaultFlags(libraryRepository.getFavorites().map { it.id })

    private suspend fun setDefaultFlags(novelIds: List<Long>) = with(libraryPreferences) {
        setNovelChapterFlags.awaitSetAllFlags(novelIds, ChapterFlags(
            unreadFilter = filterChapterByRead.get(),
            downloadedFilter = filterChapterByDownloaded.get(),
            bookmarkedFilter = filterChapterByBookmarked.get(),
            sortingMode = sortChapterBySourceOrNumber.get(),
            sortingDirection = sortChapterByAscendingOrDescending.get(),
            displayMode = displayChapterByNameOrNumber.get(),
        ))
    }
}
