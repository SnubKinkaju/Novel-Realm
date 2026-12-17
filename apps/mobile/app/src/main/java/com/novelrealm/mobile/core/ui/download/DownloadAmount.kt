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
// Modified for Novel Realm: the choices of the menu of main's novel page, with a number of the member's own and every
// chapter beside Mihon's; the chapters chosen among those the filters show.
package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList

private const val FEW_CHAPTERS = 5
private const val MANY_CHAPTERS = 10
private const val MOST_CHAPTERS = 25

/** The choices of the download menu of the bar, as Mihon's DownloadAction; [count] is the number of a fixed one. */
enum class DownloadAmount(val label: UiText, val count: Int? = null) {
    NEXT_1(UiText.Plural(R.plurals.novel_download_next_chapters_count, 1), 1),
    NEXT_5(UiText.Plural(R.plurals.novel_download_next_chapters_count, FEW_CHAPTERS), FEW_CHAPTERS),
    NEXT_10(UiText.Plural(R.plurals.novel_download_next_chapters_count, MANY_CHAPTERS), MANY_CHAPTERS),
    NEXT_25(UiText.Plural(R.plurals.novel_download_next_chapters_count, MOST_CHAPTERS), MOST_CHAPTERS),
    CUSTOM(UiText.Resource(R.string.novel_download_custom_label)),
    UNREAD(UiText.Resource(R.string.novel_download_unread_label)),
    BOOKMARKED(UiText.Resource(R.string.novel_download_bookmarked_label)),
    ALL(UiText.Resource(R.string.novel_download_all_label)),
}

/**
 * The chapters [amount] means among those the list shows, in reading order, leaving out those queued or downloaded
 * already; [custom] is the number the member typed for the custom choice.
 */
internal fun NovelChapterList.downloadTargets(amount: DownloadAmount, custom: Int, descending: Boolean): List<Chapter> {
    val free = chapters.filter { it.id !in downloadStates }.let { if (descending) it.asReversed() else it }
    val unread = free.filterNot { it.read }

    return when (amount) {
        DownloadAmount.UNREAD -> unread
        DownloadAmount.BOOKMARKED -> free.filter { it.bookmark }
        DownloadAmount.ALL -> free
        DownloadAmount.CUSTOM -> unread.take(custom)
        else -> unread.take(amount.count ?: 0)
    }
}
