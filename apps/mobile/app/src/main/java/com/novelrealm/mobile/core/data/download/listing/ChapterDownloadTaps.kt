// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the ChapterDownloadAction branches of runChapterDownloadActions in
// app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt and of downloadChapters in
// app/src/main/java/eu/kanade/tachiyomi/ui/updates/UpdatesViewModel.kt.
// Modified for Novel Realm: one function for the indicator of every list, the chapter given by id; a chapter being
// one text, its indicator spins while it downloads instead of showing a share.
package com.novelrealm.mobile.core.data.download.listing

import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.core.ui.download.ChapterDownloadPhase
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap

/** What the indicator of a chapter shows for its state in the downloads, none being NOT_DOWNLOADED. */
fun downloadIndication(state: Download.State?): ChapterDownloadIndication = ChapterDownloadIndication(when (state) {
    null, Download.State.NOT_DOWNLOADED -> ChapterDownloadPhase.NOT_DOWNLOADED
    Download.State.QUEUE -> ChapterDownloadPhase.QUEUED
    Download.State.DOWNLOADING -> ChapterDownloadPhase.DOWNLOADING
    Download.State.DOWNLOADED -> ChapterDownloadPhase.DOWNLOADED
    Download.State.ERROR -> ChapterDownloadPhase.ERROR
})

/** Mihon's answer to a tap on the indicator of [chapterId], whose state is [state]: a failed one starts the queue. */
suspend fun ChapterDownloads.onTap(tap: ChapterDownloadTap, chapterId: Long, state: Download.State?) {
    when (tap) {
        ChapterDownloadTap.START -> download(listOf(chapterId), retry = state == Download.State.ERROR)
        ChapterDownloadTap.START_NOW -> startNow(chapterId)
        ChapterDownloadTap.CANCEL -> cancel(chapterId)
        ChapterDownloadTap.DELETE -> delete(listOf(chapterId))
    }
}
