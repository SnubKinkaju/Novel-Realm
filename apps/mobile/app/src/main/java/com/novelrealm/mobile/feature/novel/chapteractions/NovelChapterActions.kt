// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, chapterSwipe, markPreviousChapterRead, markChaptersRead and bookmarkChapters
// of app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm: split out of the view model; no trackers; the download swipe answered by
// NovelDownloadActions, which knows where the chapter stands.
package com.novelrealm.mobile.feature.novel.chapteractions

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novelpage.ChapterMarkRepository
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The marks of a novel's chapters, each one local write the list shows in its next frame. A write started goes on if
 * the screen closes meanwhile, as Mihon writes the read state on the scope of the app.
 */
internal class NovelChapterActions(private val marks: ChapterMarkRepository, private val scope: CoroutineScope) {

    fun markRead(chapters: List<Chapter>, read: Boolean) = write { marks.setRead(chapters, read) }

    fun bookmark(chapters: List<Chapter>, bookmarked: Boolean) = write { marks.setBookmark(chapters, bookmarked) }

    /** Marks read every chapter before [pointer] in reading order, [shown] being the list in its [descending] order. */
    fun markPreviousRead(shown: List<Chapter>, pointer: Chapter, descending: Boolean) {
        val inReadingOrder = if (descending) shown.asReversed() else shown
        val position = inReadingOrder.indexOfFirst { it.id == pointer.id }

        if (position > 0) markRead(inReadingOrder.take(position), true)
    }

    /** The read and bookmark swipes; the download swipe goes to the downloads. */
    fun swipe(chapter: Chapter, swipe: ChapterSwipe) {
        when (swipe) {
            ChapterSwipe.ToggleRead -> markRead(listOf(chapter), !chapter.read)
            ChapterSwipe.ToggleBookmark -> bookmark(listOf(chapter), !chapter.bookmark)
            ChapterSwipe.Download, ChapterSwipe.Disabled -> Unit
        }
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { withContext(NonCancellable) { block() } }
    }
}
