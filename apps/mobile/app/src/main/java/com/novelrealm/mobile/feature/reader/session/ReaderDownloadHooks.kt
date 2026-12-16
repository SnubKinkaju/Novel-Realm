// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/reader/ReaderViewModel.kt
// (downloadNextChapters, deleteChapterIfNeeded, enqueueDeleteReadChapters, cancelQueuedDownloads and the
// chapterToDownload onCleared queues again).
// Modified for Novel Realm: the part of Mihon's reader view model that tells the downloads when, apart from its state;
// the share of the text read in place of the page number; the chapters chosen by the downloads' ReaderDownloads,
// the duplicates of a chapter read deleted with it.
package com.novelrealm.mobile.feature.reader.session

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptertext.ReaderProgressRepository
import com.novelrealm.mobile.core.data.novel.Novel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Mihon downloads ahead once the reader is past a quarter of the chapter. */
private const val DOWNLOAD_AHEAD_PERCENT = 25

/** The chapter read: its novel, where it is among the novel's chapters, and whether its text came from a download. */
data class ReadChapter(val novel: Novel, val viewer: ViewerChapters, val downloaded: Boolean)

/**
 * When the reader asks the downloads, as Mihon's: ahead once the reader is a quarter into a downloaded chapter, the
 * downloads checking that the next one is downloaded too, and a deletion once a chapter is finished. A chapter opened
 * while queued leaves the queue, and is queued again first when the reader closes before it is read.
 */
class ReaderDownloadHooks(private val repository: ReaderProgressRepository, private val scope: CoroutineScope) {

    private var downloadedAfter: Long? = null

    // Read and written on the reader's main thread, as Mihon's chapterToDownload.
    private var chapterToDownload: Long? = null

    /** Mihon's cancelQueuedDownloads, as a chapter opens: the site is not asked twice for the text on the screen. */
    fun onChapterOpened(chapterId: Long) {
        scope.launch { chapterToDownload = chapterId.takeIf { repository.downloads.cancelQueued(it) } }
    }

    /** The chapter taken out of the queue and not read through goes back first, as the reader closes. */
    fun onClosed() {
        val chapterId = chapterToDownload ?: return

        repository.launch { downloads.queueFirst(chapterId) }
    }

    /** Called as the reader reads [percent] of [read]: downloads ahead once, past a quarter. */
    fun onRead(read: ReadChapter, percent: Int) {
        if (percent > DOWNLOAD_AHEAD_PERCENT) downloadNextChapters(read)
    }

    private fun downloadNextChapters(read: ReadChapter) {
        val downloadAheadAmount = repository.preferences.download.autoDownloadWhileReading.get()
        val current = read.viewer.currChapter
        val nextChapter = read.viewer.nextChapter

        // Only ahead of a downloaded chapter, so that reading online fetches nothing.
        val wanted = downloadAheadAmount > 0 && read.downloaded

        if (!wanted || nextChapter == null || downloadedAfter == current.id) return

        downloadedAfter = current.id
        scope.launch { repository.downloads.downloadAhead(read.novel, current, nextChapter) }
    }

    /** Mihon's deletion after reading: the chapter the slots behind [finished], if read, once [finished] is. */
    fun deleteChapterIfNeeded(novel: Novel, finished: Chapter, chapters: List<Chapter>) {
        if (repository.preferences.download.removeAfterReadSlots.get() == -1) return

        // A chapter read through needs no download
        chapterToDownload = null

        repository.launch { downloads.deleteAfterRead(novel, chapters, finished) }
    }

    /** Mihon's deletion as the reader finishes: the chapters kept to delete go, after the writes queued before. */
    fun deletePending() {
        repository.launch { downloads.deletePending() }
    }
}
