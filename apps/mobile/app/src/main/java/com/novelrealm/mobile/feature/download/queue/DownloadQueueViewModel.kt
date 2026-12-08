// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.download.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The queue of downloads as Mihon's DownloadQueueScreen shows it: going or paused, each chapter and series movable. */
class DownloadQueueViewModel(private val downloadRepository: DownloadRepository) : ViewModel() {

    val uiState: StateFlow<DownloadQueueUiState> = combine(downloadRepository.queue, downloadRepository.running,
        downloadRepository.waiting, ::DownloadQueueUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, DownloadQueueUiState(downloadRepository.queue.value))

    fun onAction(action: DownloadQueueAction) {
        when (action) {
            DownloadQueueAction.Pause -> downloadRepository.pause()
            DownloadQueueAction.Resume -> downloadRepository.resume()
            DownloadQueueAction.CancelAll -> downloadRepository.clear()
            is DownloadQueueAction.Cancel -> downloadRepository.cancel(listOf(action.chapterId))
            is DownloadQueueAction.CancelSeries -> downloadRepository.cancelSeries(action.novelId)
            is DownloadQueueAction.Move -> move(action.chapterId, action.toTop)
            is DownloadQueueAction.MoveSeries -> downloadRepository.moveSeries(action.novelId, action.toTop)
            is DownloadQueueAction.Reorder -> downloadRepository.reorder(action.chapterIds)
            is DownloadQueueAction.Sort -> downloadRepository.reorder(uiState.value.items.sortedFor(action.sort))
        }
    }

    private fun move(chapterId: Long, toTop: Boolean) {
        if (toTop) downloadRepository.moveToTop(chapterId) else downloadRepository.moveToBottom(chapterId)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DownloadQueueViewModel(appContainer().downloadRepository) }
        }
    }
}
