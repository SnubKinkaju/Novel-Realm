// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the actions of app/src/main/java/eu/kanade/tachiyomi/ui/download/
// DownloadQueueScreenModel.kt (reorder, moveToTop, moveToBottom, moveSeries, cancel, cancelSeries) with the network
// check of DownloadWorker.kt.
// Modified for Novel Realm: the queue screen's view model reads the downloads through this repository; the queue tells
// why it waits, the network or Wi-Fi, which Mihon says in a notification only.
package com.novelrealm.mobile.core.data.download.work

import com.novelrealm.mobile.core.data.download.manager.DownloadManager
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.download.queue.DownloadWarning
import com.novelrealm.mobile.core.preference.settings.DownloadPreferences
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** The queue of the downloads as its screen shows and edits it. */
class DownloadQueueRepository(
    private val manager: DownloadManager,
    network: DownloadNetwork,
    preferences: DownloadPreferences,
) {

    val queue: StateFlow<List<Download>> get() = manager.queueState

    /** Whether the worker downloads now, so the screen's button pauses, or resumes otherwise. */
    val running: Flow<Boolean> get() = manager.isDownloaderRunning

    /** Why the queue cannot download now, checked every [NETWORK_CHECK] while the screen shows it. */
    val waiting: Flow<DownloadWarning?> = flow {
        while (true) {
            emit(network.issue(preferences.downloadOnlyOverWifi.get()))
            delay(NETWORK_CHECK)
        }
    }.distinctUntilChanged()

    suspend fun pause() = manager.pauseDownloads()

    fun resume() = manager.startDownloads()

    suspend fun clear() = manager.clearQueue()

    suspend fun cancel(chapterIds: Set<Long>) =
        manager.cancelQueuedDownloads(queue.value.filter { it.chapter.id in chapterIds })

    /** Puts [chapterId] first, or last, in the queue. */
    suspend fun move(chapterId: Long, toTop: Boolean) {
        val (moved, others) = queue.value.partition { it.chapter.id == chapterId }

        manager.reorderQueue(if (toTop) moved + others else others + moved)
    }

    /** Puts every chapter of [novelId] first, or last, keeping their order. */
    suspend fun moveSeries(novelId: Long, toTop: Boolean) {
        val (moved, others) = queue.value.partition { it.novel.id == novelId }

        manager.reorderQueue(if (toTop) moved + others else others + moved)
    }

    /** Orders the queue as [chapterIds], the order a drag or a sort leaves. */
    suspend fun reorder(chapterIds: List<Long>) {
        val byId = queue.value.associateBy { it.chapter.id }

        manager.reorderQueue(chapterIds.mapNotNull(byId::get))
    }

    private companion object {
        val NETWORK_CHECK = 2.seconds
    }
}
