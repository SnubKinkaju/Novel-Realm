// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/notification/
// NotificationReceiver.kt and app/src/main/java/eu/kanade/tachiyomi/data/library/LibraryUpdateWorker.kt.
// Modified for Novel Realm: the work of the buttons (mark as read, download) and the download of the new chapters as
// one class; a button of another profile does nothing.
package com.novelrealm.mobile.core.data.libraryupdate.notify

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptermark.SetReadStatus
import com.novelrealm.mobile.core.data.download.manager.DownloadManager
import com.novelrealm.mobile.core.data.download.manager.downloadChapters
import com.novelrealm.mobile.core.data.libraryupdate.run.NewChapterDownloads
import com.novelrealm.mobile.core.data.libraryupdate.run.UpdatedNovel

/** What the buttons act on: the open profile, the chapters of a novel, the read marks and the downloads. */
class ActionParts(
    val profile: suspend () -> String,
    val chaptersOf: suspend (Long) -> List<Chapter>,
    val setReadStatus: SetReadStatus,
    val downloads: () -> DownloadManager,
)

/** Mihon's buttons of a novel's notification, and its download of the new chapters the settings ask for. */
class LibraryUpdateActions(
    private val parts: ActionParts,
    private val newChapterDownloads: NewChapterDownloads,
    private val notifier: LibraryUpdateNotifier,
) {

    suspend fun markRead(action: ChapterButton) {
        if (parts.profile() != action.profile) return

        val found = parts.chaptersOf(action.novelId).filter { it.id in action.chapterIds }

        parts.setReadStatus.await(true, found)
        notifier.dismiss(action.profile, action.novelId)
    }

    suspend fun download(action: ChapterButton) {
        if (parts.profile() != action.profile) return

        parts.downloads().downloadChapters(action.novelId, action.chapterIds)
        notifier.dismiss(action.profile, action.novelId)
    }

    /** Queues the new chapters the settings download, then starts the queue once the update ended. */
    suspend fun downloadNew(updated: List<UpdatedNovel>) {
        val manager = parts.downloads()
        var queued = false

        updated.forEach { (novel, found) ->
            val chosen = newChapterDownloads.await(novel, found)

            if (chosen.isNotEmpty()) {
                // Not while the update runs: the sites may not like it
                manager.downloadChapters(novel, chosen, autoStart = false)
                queued = true
            }
        }

        if (queued) manager.startDownloads()
    }
}
