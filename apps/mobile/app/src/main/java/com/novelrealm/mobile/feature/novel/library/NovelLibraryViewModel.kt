package com.novelrealm.mobile.feature.novel.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.mobile.core.network.hasReason
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration
import com.novelrealm.mobile.core.ui.shelfchoice.toUiText
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.core.data.membership.ShelfUndoWriter
import java.net.HttpURLConnection.HTTP_CONFLICT
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NovelLibraryViewModel(
    private val novelId: Long,
    private val library: LibraryRepository,
    private val shelves: ShelfFilingRepository,
    private val browse: LibraryBrowseRepository,
) : ViewModel() {
    private val state = MutableStateFlow(NovelLibraryUiState(novelId))
    val uiState: StateFlow<NovelLibraryUiState> = state.asStateFlow()

    private val undoWriter = ShelfUndoWriter(shelves, library)
    private val initialLoad = viewModelScope.launch { reload() }

    private suspend fun reload(): LibraryItemResponse? {
        val summary = shelves.summary()
        val entry = shelves.entry(novelId)
        state.update { it.withLibraryResults(summary, entry) }

        return entry.dataOrNull()
    }

    fun onAction(action: NovelLibraryAction) {
        if (state.value.busy) return

        if (action == NovelLibraryAction.Dismiss) {
            state.update { it.copy(picker = false) }

            return
        }

        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                initialLoad.join()

                val before = state.value

                if (action == NovelLibraryAction.Add && before.undo != null && !before.inLibrary) {
                    finishNotice(NovelLibraryAction.FinishNotice(before.undo.id, true))

                    return@launch
                }

                handle(action)

                if (action == NovelLibraryAction.Add || action == NovelLibraryAction.RemoveFromLibrary ||
                    action is NovelLibraryAction.ApplyShelves) {
                    state.update { it.afterFiling(before) }
                }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    private suspend fun handle(action: NovelLibraryAction) {
        when (action) {
            NovelLibraryAction.Add -> saved(shelves.add(novelId))
            NovelLibraryAction.Manage -> {
                val entry = reload()
                state.update { it.openPicker(entry != null) }
            }
            NovelLibraryAction.ClearError -> state.update { it.copy(error = null) }
            NovelLibraryAction.Dismiss -> Unit
            is NovelLibraryAction.FinishNotice -> finishNotice(action)
            is NovelLibraryAction.ApplyShelves -> apply(action)
            is NovelLibraryAction.SelectStatus -> {
                val result = library.updateStatus(novelId, ReadingStatus.valueOf(action.status))

                if (result is ApiResult.Error) fail(result) else reload()
            }
            NovelLibraryAction.RemoveFromLibrary -> remove()
        }
    }

    private suspend fun finishNotice(action: NovelLibraryAction.FinishNotice) {
        val undo = state.value.undo?.takeIf { it.id == action.id } ?: return

        if (!action.undo) {
            state.update { it.copy(notice = null, undo = null) }

            return
        }

        val result = undoWriter.restore(novelId, undo) { placement ->
            state.update { it.copy(entry = placement, undo = undo.copy(after = placement)) }
        }

        when (result) {
            is ShelfRestoration.Restored -> state.update {
                it.copy(entry = result.value, picker = it.picker,
                    notice = null, undo = null)
            }
            is ShelfRestoration.Conflict -> {
                reload()
                state.update { it.copy(error = result.toUiText(), notice = null, undo = null) }
            }
            is ShelfRestoration.Failure -> {
                val message = result.error.toUiText()
                val transient = result.error.code?.let { it >= java.net.HttpURLConnection.HTTP_INTERNAL_ERROR } != false

                if (!transient) reload()

                state.update { page ->
                    if (transient) page.copy(undo = page.undo?.copy(id = java.util.UUID.randomUUID().toString(),
                        retrying = true), notice = message)
                    else page.copy(error = message, notice = null, undo = null)
                }
            }
        }
    }

    private suspend fun apply(action: NovelLibraryAction.ApplyShelves) {
        val current = state.value
        val body = FilingRequest(
            expectedMembershipVersion = current.entry?.membershipVersion,
            expectedShelfVersion = current.summary?.shelfVersion,
            placement = ShelfPlacementRequest(action.selectedIds.sorted(), action.names),
        )

        if (current.inLibrary) saved(shelves.replace(novelId, body), body.placement)
        else saved(shelves.add(novelId, body))

        state.update { if (it.error == null && it.inLibrary) it.copy(picker = false) else it }
    }

    private suspend fun saved(result: ApiResult<LibraryItemResponse>, expected: ShelfPlacementRequest? = null) {
        when (result) {
            is ApiResult.Success -> {
                val summary = shelves.summary().dataOrNull()
                state.update { it.withPlacement(result.data, summary) }
            }
            is ApiResult.Error -> recoverPlacement(result, expected)
        }
    }

    private suspend fun recoverPlacement(error: ApiResult.Error, expected: ShelfPlacementRequest?) {
        when {
            error.reason == "CATEGORY_SELECTION_REQUIRED" || error.hasReason("STALE_SELECTION", HTTP_CONFLICT) -> {
                reload()
                state.update { it.copy(picker = true, error = if (it.picker) error.toUiText() else null) }
            }

            error.code == null -> {
                val entry = reload()
                state.update {
                    if (entry != null && it.matchesPlacement(expected)) it.withPlacement(entry, it.summary)
                    else it.copy(error = error.toUiText())
                }
            }
            else -> fail(error)
        }
    }

    private fun fail(result: ApiResult.Error) = state.update { it.copy(error = result.toUiText()) }

    private suspend fun remove() {
        val item = state.value.entry ?: return
        val result = browse.remove(listOf(SelectedEntryRequest(item.membershipVersion, novelId)))

        when (result) {
            is ApiResult.Success -> state.update { it.copy(entry = null, picker = false) }
            is ApiResult.Error -> {
                if (result.hasReason("STALE_SELECTION", HTTP_CONFLICT)) reload()
                fail(result)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                val novel = createSavedStateHandle().toRoute<NovelDetailRoute>().novelId
                NovelLibraryViewModel(novel, container.libraryRepository, container.shelfFilingRepository,
                    container.libraryBrowseRepository)
            }
        }
    }
}
