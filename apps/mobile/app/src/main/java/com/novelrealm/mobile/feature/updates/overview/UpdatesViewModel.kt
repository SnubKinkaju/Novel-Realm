// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.updates.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadRequest
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.freshness.Freshness
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.updates.UpdatesRepository
import com.novelrealm.mobile.core.designsystem.gesture.selectedRange
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.Sanitized
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.presentationMessage
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.di.appContainer
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Mihon's Updates tab: the new chapters of the library, each with its download, and what the selection does to them —
 * download, delete, mark read or unread, bookmark. The last updates loaded draw at once from the device, and a return
 * within the window of [Freshness] asks the server nothing.
 */
class UpdatesViewModel(
    private val updatesRepository: UpdatesRepository,
    settingsStore: DownloadSettingsStore,
    private val downloadRepository: DownloadRepository,
    private val novelRepository: NovelRepository,
    private val progressRepository: ProgressRepository,
    private val novelReadingRepository: NovelReadingRepository,
) : ViewModel() {
    private val content = MutableStateFlow(UpdatesUiState())
    /** A pull always asks; a novel or a chapter opened from the list, where it may change, makes it stale. */
    private val freshness = Freshness()
    private var refreshJob: Job? = null

    private val restored = viewModelScope.launch {
        val cached = updatesRepository.cached() ?: return@launch

        content.update { if (it.entries == null) it.copy(entries = cached) else it }
    }

    val uiState: StateFlow<UpdatesUiState> = combine(content, downloadRepository.allStatuses,
        settingsStore.settings) { state, statuses, settings ->
        state.copy(statuses = statuses, downloadedOnly = settings.downloadedOnly)
    }.withRows().stateIn(viewModelScope, SharingStarted.Eagerly, UpdatesUiState())

    fun onAction(action: UpdatesAction) {
        when (action) {
            UpdatesAction.Refresh -> refresh(quiet = false)
            UpdatesAction.Resume -> if (!freshness.fresh) refresh(quiet = true)
            is UpdatesAction.MessageShown -> content.update { state ->
                state.copy(notices = state.notices.filterNot { it.id == action.id })
            }
            is UpdatesAction.Select, UpdatesAction.SelectAll, UpdatesAction.InvertSelection -> select(action)
            UpdatesAction.ClearSelection -> clearSelection()
            is UpdatesAction.Download -> onTap(action.chapterId, action.tap)
            UpdatesAction.DownloadSelected -> selectedThen { download(it.filterNot(uiState.value::isDownloaded)) }
            UpdatesAction.DeleteSelected -> selectedThen { delete(it.filter(uiState.value::isDownloaded)) }
            is UpdatesAction.MarkSelectedRead -> selectedThen { markRead(it, action.read) }
            is UpdatesAction.BookmarkSelected -> selectedThen { bookmark(it, action.bookmarked) }
            is UpdatesAction.OpenNovel, is UpdatesAction.OpenChapter -> freshness.invalidate()
        }
    }

    /** The answer lands after the updates kept on the device, so these never replace a fresher answer. */
    private fun refresh(quiet: Boolean) {
        refreshJob?.cancel()
        content.update { it.reloading(pull = !quiet) }
        refreshJob = viewModelScope.launch {
            val result = updatesRepository.recentUpdates()
            restored.join()

            when (result) {
                is ApiResult.Success -> {
                    freshness.loaded()
                    content.update { it.loaded(result.data) }
                }
                is ApiResult.Error -> content.update { it.failed(result.presentationMessage(Sanitized)) }
            }
        }
    }

    private fun select(action: UpdatesAction) = content.update {
        val visible = uiState.value.visibleIds
        val selection = when (action) {
            is UpdatesAction.Select -> selectedRange(visible, it.selection, action.chapterId, action.extend).toSet()
            UpdatesAction.InvertSelection -> visible.toSet() - it.selection
            else -> visible.toSet()
        }

        it.copy(selection = selection)
    }

    private fun clearSelection() = content.update { it.copy(selection = emptySet()) }

    /** The actions of the selection end it, as Mihon's do. */
    private fun selectedThen(apply: (List<UpdateEntryResponse>) -> Unit) {
        val selected = uiState.value.selected

        clearSelection()

        if (selected.isNotEmpty()) apply(selected)
    }

    private fun onTap(chapterId: Long, tap: ChapterDownloadTap) {
        val entry = content.value.entries.orEmpty().firstOrNull { it.chapterId == chapterId } ?: return

        when (tap) {
            ChapterDownloadTap.START -> download(listOf(entry))
            ChapterDownloadTap.START_NOW -> download(listOf(entry), first = true)
            ChapterDownloadTap.CANCEL -> downloadRepository.cancel(listOf(chapterId))
            ChapterDownloadTap.DELETE -> delete(listOf(entry))
        }
    }

    /** The queue keeps each novel's page for reading offline, which it asks the server for once per novel. */
    private fun download(entries: List<UpdateEntryResponse>, first: Boolean = false) {
        entries.groupBy { it.novelId }.forEach { (novelId, chapters) ->
            viewModelScope.launch {
                val novel = novelRepository.getNovelDetail(novelId).dataOrNull() ?: return@launch

                downloadRepository.enqueue(DownloadRequest(novel, chapters.map { it.toChapter() }), first)
            }
        }
    }

    private fun delete(entries: List<UpdateEntryResponse>) {
        entries.groupBy { it.novelId }.forEach { (novelId, chapters) ->
            downloadRepository.delete(novelId, chapters.map { it.chapterId })
        }
    }

    private fun markRead(entries: List<UpdateEntryResponse>, read: Boolean) {
        val ids = entries.map { it.chapterId }

        viewModelScope.launch {
            if (progressRepository.markBatch(ids, read) is ApiResult.Success) {
                change(ids) { it.copy(read = read, scrollPosition = 0) }
            }
        }
    }

    private fun bookmark(entries: List<UpdateEntryResponse>, bookmarked: Boolean) {
        entries.groupBy { it.novelId }.forEach { (novelId, chapters) ->
            val ids = chapters.map { it.chapterId }

            viewModelScope.launch {
                if (novelReadingRepository.mark(novelId, ids, bookmarked, bookmark = true) is ApiResult.Success) {
                    change(ids) { it.copy(bookmarked = bookmarked) }
                }
            }
        }
    }

    private fun change(ids: List<Long>, edit: (UpdateEntryResponse) -> UpdateEntryResponse) = content.update { state ->
        state.copy(entries = state.entries?.map { if (it.chapterId in ids) edit(it) else it })
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                UpdatesViewModel(container.updatesRepository, container.downloadSettingsStore,
                    container.downloadRepository, container.novelRepository, container.progressRepository,
                    container.novelReadingRepository)
            }
        }
    }
}

/** The rows of each state, built off the main thread as Mihon's, each keeping the rows of the previous one it can. */
private fun Flow<UpdatesUiState>.withRows(computation: CoroutineDispatcher = Dispatchers.Default) =
    scan(UpdatesUiState()) { previous, state -> state.withItems(previous.items, ZoneId.systemDefault()) }
        .flowOn(computation)

private val UpdatesUiState.visibleIds: List<Long> get() = visible.map { it.chapterId }
