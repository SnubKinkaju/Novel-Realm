// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, runChapterDownloadActions, the Download branch of chapterSwipe,
// runDownloadAction, deleteChapters, hasDownloads and deleteDownloads of
// app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm: split out of the view model; a download asked goes on if the screen closes meanwhile.
package com.novelrealm.mobile.feature.novel.download

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.download.listing.hasDownloads
import com.novelrealm.mobile.core.data.download.listing.onTap
import com.novelrealm.mobile.core.data.download.listing.targets
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.core.ui.download.DownloadAmount
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The downloads the novel page asks for: a row's indicator or swipe, the menu of the bar, the selection, a removal. */
internal class NovelDownloadActions(private val downloads: () -> ChapterDownloads, private val scope: CoroutineScope,
    private val onQueued: () -> Unit) {

    /** A tap on the indicator of [chapter], which stands at [state] in the downloads. */
    fun tap(chapter: Chapter, tap: ChapterDownloadTap, state: Download.State?) {
        start(queued = tap == ChapterDownloadTap.START || tap == ChapterDownloadTap.START_NOW) {
            downloads().onTap(tap, chapter.id, state)
        }
    }

    /** Mihon's download swipe: started, cancelled or deleted as the chapter stands. */
    fun swipe(chapter: Chapter, state: Download.State?) = tap(chapter, when (state) {
        null, Download.State.NOT_DOWNLOADED, Download.State.ERROR -> ChapterDownloadTap.START_NOW
        Download.State.QUEUE, Download.State.DOWNLOADING -> ChapterDownloadTap.CANCEL
        Download.State.DOWNLOADED -> ChapterDownloadTap.DELETE
    }, state)

    /** Queues the [selected] chapters of [novel] that are not on the device, as Mihon's selection does. */
    fun download(novel: Novel, selected: List<Chapter>, list: NovelChapterList) {
        val states = list.downloadStates
        val missing = selected.filter { states[it.id] != Download.State.DOWNLOADED }

        if (missing.isNotEmpty()) start(queued = true) {
            downloads().download(novel, missing, retry = missing.any { states[it.id] == Download.State.ERROR })
        }
    }

    /** The choice [amount] of the menu of the bar, [custom] the number typed for the custom one. */
    fun downloadNext(novel: Novel, list: NovelChapterList, amount: DownloadAmount, custom: Int) {
        val targets = list.downloadTargets(amount, custom, novel.sortDescending())

        if (targets.isNotEmpty()) start(queued = true) { downloads().download(novel, targets) }
    }

    /** Deletes the downloads of the [selected] chapters of [novel]. */
    fun delete(novel: Novel, selected: List<Chapter>) = start { downloads().delete(novel, selected) }

    fun hasDownloads(novel: Novel): Boolean = downloads().hasDownloads(novel)

    /** Every download of [novel], as Mihon deletes them once it left the library and the member asked. */
    fun deleteAll(novel: Novel) = start { downloads().deleteNovel(novel) }

    private fun start(queued: Boolean = false, block: suspend () -> Unit) {
        scope.launch {
            withContext(NonCancellable) { block() }

            if (queued && isActive) onQueued()
        }
    }
}

/** The novel page applies its filters before choosing chapters in reading order. */
internal fun NovelChapterList.downloadTargets(amount: DownloadAmount, custom: Int, descending: Boolean): List<Chapter> =
    amount.targets(if (descending) chapters.asReversed() else chapters, downloadStates.keys, custom)
