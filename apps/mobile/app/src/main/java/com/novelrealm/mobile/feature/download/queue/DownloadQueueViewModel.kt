// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/download/
// DownloadQueueScreenModel.kt.
// Modified for Novel Realm: one list of values rather than adapter items per source, renewed as a chapter changes
// state or its site asks the queue to wait; the edits go through DownloadQueueRepository.
package com.novelrealm.mobile.feature.download.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.download.work.DownloadQueueRepository
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The queue of downloads as Mihon's DownloadQueueScreen shows it: going or paused, each chapter and series movable. */
class DownloadQueueViewModel(private val queueRepository: DownloadQueueRepository) : ViewModel() {

    val uiState: StateFlow<DownloadQueueUiState> = combine(
        rowsOf(queueRepository),
        queueRepository.running,
        queueRepository.waiting,
        ::DownloadQueueUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        DownloadQueueUiState(queueRepository.queue.value.map(Download::toRow)))

    fun onAction(action: DownloadQueueAction) {
        viewModelScope.launch {
            when (action) {
                DownloadQueueAction.Pause -> queueRepository.pause()
                DownloadQueueAction.Resume -> queueRepository.resume()
                DownloadQueueAction.CancelAll -> queueRepository.clear()
                is DownloadQueueAction.Cancel -> queueRepository.cancel(setOf(action.chapterId))
                is DownloadQueueAction.CancelSeries -> queueRepository.cancel(seriesOf(action.novelId))
                is DownloadQueueAction.Move -> queueRepository.move(action.chapterId, action.toTop)
                is DownloadQueueAction.MoveSeries -> queueRepository.moveSeries(action.novelId, action.toTop)
                is DownloadQueueAction.Reorder -> queueRepository.reorder(action.chapterIds)
                is DownloadQueueAction.Sort -> queueRepository.reorder(uiState.value.rows.sortedFor(action.sort))
            }
        }
    }

    private fun seriesOf(novelId: Long): Set<Long> =
        queueRepository.queue.value.filter { it.novel.id == novelId }.mapTo(HashSet()) { it.chapter.id }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        val Factory = viewModelFactory {
            initializer { DownloadQueueViewModel(appContainer().downloads.queueRepository) }
        }
    }
}

/** The rows of the queue, made again when a chapter of it changes state or its site asks the queue to wait. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun rowsOf(repository: DownloadQueueRepository): Flow<List<QueueRow>> =
    repository.queue.flatMapLatest { downloads ->
        downloads.flatMap { listOf(it.statusFlow, it.waitFlow) }.merge()
            .map { }
            .onStart { emit(Unit) }
            .conflate()
            .map { downloads.map(Download::toRow) }
    }
