// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/MangaScreenConstants.kt
// (DownloadAction) and runDownloadAction, getUnreadChapters, getUnreadChaptersSorted and getBookmarkedChapters of
// app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm to skip both stored and queued chapters before counting the next unread chapters.
package com.novelrealm.mobile.core.data.download.listing

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.ui.download.DownloadAmount

fun DownloadAmount.targets(chapters: List<Chapter>, unavailable: Set<Long>, custom: Int = 0): List<Chapter> {
    val free = chapters.filter { it.id !in unavailable }

    return when (this) {
        DownloadAmount.UNREAD -> free.filterNot { it.read }
        DownloadAmount.BOOKMARKED -> free.filter { it.bookmark }
        DownloadAmount.ALL -> free
        DownloadAmount.CUSTOM -> free.filterNot { it.read }.take(custom)
        else -> free.filterNot { it.read }.take(count ?: 0)
    }
}
