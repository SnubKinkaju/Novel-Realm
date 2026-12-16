// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/model/Download.kt.
// Modified for Novel Realm: manga renamed novel; a chapter is one text, so the progress is that of its one request
// instead of the average of its pages; the site's failure and the end of the pause a site asked for are kept beside
// the state, for the queue screen and the notification; DownloadManager's statusFlow and progressFlow are extensions
// of the queue here.
package com.novelrealm.mobile.core.data.download.queue

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.catalogue.Source
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart

/** One chapter of the queue, with the source it is read from and the novel it belongs to. */
data class Download(
    val source: Source,
    val novel: Novel,
    val chapter: Chapter,
) {
    private val mutableStatus = MutableStateFlow(State.NOT_DOWNLOADED)
    private val mutableProgress = MutableStateFlow(0)
    private val mutableWait = MutableStateFlow(NO_WAIT)

    val statusFlow: StateFlow<State> = mutableStatus.asStateFlow()

    /** From 0 to 100: a chapter is one request, so it is 0 until its text is written, then 100. */
    val progressFlow: StateFlow<Int> = mutableProgress.asStateFlow()

    /** Until when, in epoch milliseconds, the site of the chapter asked the app to wait; [NO_WAIT] when it did not. */
    val waitFlow: StateFlow<Long> = mutableWait.asStateFlow()

    var status: State
        get() = mutableStatus.value
        set(value) {
            mutableStatus.value = value
        }

    var progress: Int
        get() = mutableProgress.value
        set(value) {
            mutableProgress.value = value
        }

    var waitsUntil: Long
        get() = mutableWait.value
        set(value) {
            mutableWait.value = value
        }

    /** The code of the site's failure of the last attempt, such as `SITE_CHAPTER_LOCKED`; null when unknown. */
    @Volatile
    var failure: String? = null

    /** Mihon's states, in its order: a state up to [DOWNLOADING] still has work to do. */
    enum class State { NOT_DOWNLOADED, QUEUE, DOWNLOADING, DOWNLOADED, ERROR }

    companion object {
        const val NO_WAIT = 0L
        const val COMPLETE = 100
    }
}

/** Each download of the queue whose status changes, the downloads running first: Mihon's DownloadManager.statusFlow. */
fun StateFlow<List<Download>>.statusFlow(): Flow<Download> = changesOf { it.statusFlow }

/** Each download of the queue whose progress changes, the downloads running first. */
fun StateFlow<List<Download>>.progressFlow(): Flow<Download> = changesOf { it.progressFlow }

@OptIn(ExperimentalCoroutinesApi::class)
private fun StateFlow<List<Download>>.changesOf(flowOf: (Download) -> Flow<*>): Flow<Download> =
    flatMapLatest { downloads -> downloads.map { download -> flowOf(download).drop(1).map { download } }.merge() }
        .onStart { emitAll(value.filter { it.status == Download.State.DOWNLOADING }.asFlow()) }
