package com.novelrealm.mobile.feature.history.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.data.history.HistoryVisibilityStore
import com.novelrealm.mobile.core.data.history.HistoryEntryStore
import com.novelrealm.mobile.core.data.history.HistorySnapshotStore
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy.ServerMessage
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.history.loading.HistoryLoader
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel internal constructor(
    private val historyRepository: HistoryRepository,
    snapshots: HistorySnapshotStore,
    private val library: LibraryRepository,
    private val hiddenStore: HistoryVisibilityStore,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = mutableUiState.asStateFlow()

    private val pages = HistoryLoader(viewModelScope, mutableUiState, { change -> mutableUiState.update(change) },
        historyRepository, snapshots)
    private var libraryJob: Job? = null

    init {
        viewModelScope.launch {
            val hidden = hiddenStore.load()
            mutableUiState.update { it.copy(hidden = hidden + it.hidden) }

            snapshots.read()?.let(pages::restore)
            pages.reveal()
        }
    }

    fun onAction(action: HistoryAction) {
        when (action) {
            HistoryAction.Resume -> if (pages.stale) refresh() else readMembers()
            HistoryAction.Refresh -> refresh()
            HistoryAction.Disconnected -> disconnect()
            HistoryAction.LoadMore -> pages.loadMore()
            HistoryAction.AskClearAll -> prompt(HistoryDeletion.All)
            is HistoryAction.Hide -> dismiss(action)
            is HistoryAction.Resolve -> resolve(action)
            is HistoryAction.AskClearEntry -> prompt(HistoryDeletion.Entry(action.chapterId))
            HistoryAction.CancelClear -> prompt(null)
            is HistoryAction.ConfirmClear -> confirm(action.wholeNovel)
            is HistoryAction.AddToLibrary -> addToLibrary(action.novelId)
            HistoryAction.OpenExplore, is HistoryAction.OpenReader, is HistoryAction.OpenNovel -> Unit
        }
    }

    private fun prompt(deletion: HistoryDeletion?) {
        mutableUiState.update { if (it.deleting) it else it.copy(deletion = deletion, error = null) }
    }

    private fun refresh() {
        if (mutableUiState.value.deleting) return

        readMembers()
        pages.refresh()
    }

    /** The novels of the library, which a return reads from memory while they are fresh. */
    private fun readMembers() {
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            library.memberIds().dataOrNull()?.let { ids -> mutableUiState.update { it.copy(libraryIds = ids) } }
        }
    }

    private fun disconnect() {
        pages.cancel()
        mutableUiState.update {
            it.copy(isLoading = false, isRefreshing = false, isLoadingMore = false, isOffline = true,
                deletion = null)
        }
    }

    private fun confirm(wholeNovel: Boolean) {
        val state = mutableUiState.value
        val target = state.deletion ?: return

        if (!state.canConfirm(wholeNovel) || target is HistoryDeletion.Entry && !wholeNovel) return

        val entry = (target as? HistoryDeletion.Entry)?.let { selected ->
            state.visibleEntries.firstOrNull { it.chapterId == selected.chapterId }
        }

        if (target is HistoryDeletion.Entry && entry == null) {
            prompt(null)
        } else {
            pages.cancel()
            mutableUiState.update {
                it.copy(deleting = true, isLoading = false, isLoadingMore = false, isRefreshing = false, error = null)
            }

            viewModelScope.launch {
                clearOnServer(entry)
            }
        }
    }

    private fun dismiss(action: HistoryAction.Hide) {
        val state = mutableUiState.value

        if (state.deleting || state.visibleEntries.none { it.chapterId == action.chapterId
            && it.readAt == action.readAt }) return

        mutableUiState.update { it.copy(deleting = true, error = null) }
        viewModelScope.launch {
            val reading = hiddenStore.hide(action.chapterId, action.readAt)
            mutableUiState.update {
                if (reading == null) it.copy(deleting = false,
                    error = UiText.Resource(R.string.history_remove_failed_message))
                else it.copy(hidden = it.hidden + (reading.chapterId to reading.readAt), deleting = false,
                    removals = it.removals + reading)
            }

            if (reading != null) pages.reveal()
        }
    }

    private fun resolve(action: HistoryAction.Resolve) {
        val reading = action.reading

        if (reading !in mutableUiState.value.removals) return

        mutableUiState.update { it.copy(removals = it.removals - reading) }

        if (action.undo) viewModelScope.launch {
            val restored = hiddenStore.restore(reading)
            mutableUiState.update {
                when {
                    !restored -> it.copy(error = UiText.Resource(R.string.history_restore_failed_message), removals =
                        it.removals + reading)
                    it.hidden[reading.chapterId] == reading.readAt -> it.copy(hidden = it.hidden - reading.chapterId)
                    else -> it
                }
            }
        }
    }

    private suspend fun clearOnServer(entry: HistoryEntryResponse?) {
        val result = if (entry == null) historyRepository.clearAll() else historyRepository.clearNovel(entry.novelId)

        when (result) {
            is ApiResult.Success -> {
                mutableUiState.update { state ->
                    val kept = entry?.let { removed ->
                        state.entries.filterNot { it.novelId == removed.novelId }
                    }.orEmpty()

                    state.copy(entries = kept, deleting = false, deletion = null,
                        endReached = entry == null || state.endReached)
                }

                pages.cleared()
            }
            is ApiResult.Error -> mutableUiState.update {
                it.copy(deleting = false, error = result.toUiText(ServerMessage))
            }
        }
    }

    private fun addToLibrary(id: Long) {
        val state = mutableUiState.value

        val eligible = state.libraryIds?.contains(id) == false

        if (!eligible || state.isOffline || id in state.adding) return

        libraryJob?.cancel()

        mutableUiState.update { it.copy(adding = it.adding + id, error = null) }
        viewModelScope.launch {
            when (val result = library.add(id)) {
                is ApiResult.Success -> mutableUiState.update {
                    it.copy(libraryIds = it.libraryIds.orEmpty() + id, adding = it.adding - id)
                }
                is ApiResult.Error -> mutableUiState.update {
                    it.copy(error = result.toUiText(ServerMessage), adding = it.adding - id)
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = appContainer()
                val context = checkNotNull(this[APPLICATION_KEY])
                val store = HistoryEntryStore(context) {
                    app.sessionStore.userId() ?: (app.userRepository.getMe() as? ApiResult.Success)?.data?.id
                }

                val snapshots = HistorySnapshotStore(File(context.noBackupFilesDir, "history"),
                    app.sessionStore::userId, app.network.json, readings = app.historyChanges::version)

                HistoryViewModel(app.historyRepository, snapshots, app.libraryRepository, store)
            }
        }
    }
}
