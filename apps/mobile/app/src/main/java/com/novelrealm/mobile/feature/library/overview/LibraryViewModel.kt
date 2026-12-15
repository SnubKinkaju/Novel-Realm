package com.novelrealm.mobile.feature.library.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.freshness.Freshness
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshotStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.library.cache.keepSnapshots
import com.novelrealm.mobile.feature.library.cache.keepingOnlyOpenTab
import com.novelrealm.mobile.feature.library.cache.openedOn
import com.novelrealm.mobile.feature.library.resume.CoverResumes
import com.novelrealm.mobile.feature.library.selection.LibraryBatchEditor
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.feature.library.selection.withNotice
import com.novelrealm.mobile.feature.library.shelves.ShelfWrites
import com.novelrealm.mobile.feature.library.tabs.missingTabTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

class LibraryViewModel internal constructor(
    private val library: LibraryBrowseRepository,
    private val filing: ShelfFilingRepository,
    private val displayStore: LibraryDisplayStore,
    private val snapshotStore: LibrarySnapshotStore,
    private val entries: LibraryRepository,
    progress: ProgressRepository,
) : ViewModel() {
    private val reader = snapshotStore.currentOwner
    private val editor = LibraryBatchEditor(library, filing, entries, progress)
    private val state = MutableStateFlow(LibraryUiState(criteria = displayStore.lastCriteria(),
        display = displayStore.read()))
    val uiState: StateFlow<LibraryUiState> = state.asStateFlow()
    private val covers = CoverResumes(viewModelScope, library.resume) { id, target ->
        state.update { it.withResumeTarget(id, target) }
    }

    private val paging = LibraryPaging(viewModelScope, library, displayStore) { transform ->
        state.updateAndGet(transform)
    }

    private val shelves = ShelfWrites(viewModelScope, filing, { transform -> state.updateAndGet(transform) }) {
        changed()
    }

    /** A pull, a change to the shelves or a new notification, which may announce new chapters, makes it stale. */
    private val freshness = Freshness()
    private var unreadNotifications: Long? = null
    private var refreshJob: Job? = null
    private var headersJob: Job? = null

    init {
        // Preloaded since the start of the process, the snapshot is usually there already: then this applies it before
        // the first composition, since the scope's dispatcher runs it at once.
        viewModelScope.launch {
            val opened = snapshotStore.read(reader)
            state.update { it.openedOn(opened) }
            state.keepSnapshots(snapshotStore, reader, opened)
        }
    }

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.Start -> start(action.unreadNotifications)
            LibraryAction.Refresh -> refresh(pull = true)
            is LibraryAction.Browse -> paging.browse(state.value, action.criteria)
            LibraryAction.LoadMore -> paging.loadMore(state.value)
            is LibraryAction.VisibleCovers -> covers.show(action.ids)
            is LibraryAction.SelectScope -> paging.selectScope(state.value, action.invert)
            is LibraryAction.Select -> state.update { it.select(action.novelId, action.range) }
            is LibraryAction.ChooseNovels -> {
                state.update { it.copy(filingShelfId = action.shelfId, selection = emptySet(), rangeAnchor = null) }

                val current = state.value
                paging.browse(current, current.criteria.copy(scope = ShelfScopeType.ALL, categoryId = null))
            }
            LibraryAction.EndSelection -> endSelection()
            LibraryAction.DismissMessage -> state.update { it.copy(notices = it.notices.drop(1)) }
            is LibraryAction.ResolveNotice -> resolveNotice(action)
            is LibraryAction.OpenNovel, is LibraryAction.OpenChapter,
            LibraryAction.OpenExplore -> Unit
            else -> edit(action)
        }
    }

    internal suspend fun randomNovel(): Long? {
        val downloads = state.value.downloads.takeIf { it.filtering }

        return when (val result = library.randomNovel(state.value.criteria, downloads?.let { it::accepts })) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> {
                state.update { it.withNotice(result.libraryMessage()) }
                null
            }
        }
    }

    private fun endSelection() {
        val shelf = state.value.filingShelfId
        state.update { it.copy(filingShelfId = null, selection = emptySet(), rangeAnchor = null) }

        if (shelf != null && state.value.summary?.categories.orEmpty().any { it.id == shelf }) {
            val current = state.value
            paging.browse(current, current.criteria.copy(scope = ShelfScopeType.CATEGORY, categoryId = shelf))
        }
    }

    private fun edit(action: LibraryAction) {
        when (action) {
            is LibraryAction.ChangeDisplay -> {
                displayStore.write(action.display)
                state.update { it.copy(display = action.display) }
            }
            is LibraryAction.ApplyBatch -> apply(action.action)
            is LibraryAction.ShowDownloads -> state.update { it.withDownloads(action.downloads) }
            // An update of the library that ended brings new chapters: the library loads again, without the pull.
            LibraryAction.UpdateFinished -> refresh(pull = false)
            is LibraryAction.Notify -> state.update { it.withNotice(action.text) }
            else -> shelves.edit(state.value, action)
        }
    }

    /** A return to the tab reloads the library when it is stale, or when a notification may bring news. */
    private fun start(unread: Long) {
        if (unread > (unreadNotifications ?: unread)) freshness.invalidate()

        unreadNotifications = unread
        state.update { it.copy(display = displayStore.read()) }

        if (freshness.fresh) revalidate() else refresh(pull = false)
    }

    /** Within the window only the shelves are asked: a novel added, removed or read elsewhere changes their counts. */
    private fun revalidate() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val shelves = filing.summary().dataOrNull()

            if (shelves != null && shelves != state.value.summary) refresh(pull = false)
        }
    }

    /**
     * The shelves, the preference and the remembered tab are asked together, so the grid needs one round trip; a
     * second page is asked only when the shelves no longer hold the remembered tab. The headers of the covers are asked
     * again beside them, the novels of the library having perhaps changed, without holding the page.
     */
    private fun refresh(pull: Boolean) {
        refreshJob?.cancel()
        headersJob?.cancel()
        covers.refresh()
        freshness.invalidate()
        state.update { it.copy(refreshing = pull, display = displayStore.read()) }
        headersJob = viewModelScope.launch {
            val headers = entries.coverHeaders()

            state.update { it.copy(coverHeaders = headers) }
        }

        refreshJob = viewModelScope.launch {
            val shelves = async { filing.summary() }
            val preference = async { filing.preference() }
            val remembered = paging.browse(state.value, state.value.criteria, refresh = true)
            val summary = shelves.await()
            state.update { it.withOverview(summary, preference.await()) }

            val moved = retarget(summary.dataOrNull())?.let { paging.browse(state.value, it, refresh = true) }
            (moved ?: remembered).join()

            if (state.value.error == null && state.value.overviewError == null) freshness.loaded()
        }
    }

    /** The first tab, when the shelves just loaded no longer hold the open one; filing a shelf keeps its scope. */
    private fun retarget(summary: ShelfSummaryResponse?): LibraryCriteria? =
        summary?.takeIf { state.value.filingShelfId == null }?.let { missingTabTarget(state.value.criteria, it) }

    /** A change to the shelves: only the open tab is still trusted, and the library loads again. */
    private fun changed() {
        state.update { it.keepingOnlyOpenTab() }
        refresh(pull = false)
    }

    private fun apply(action: LibrarySelectionAction) {
        if (state.value.busy) return

        val criteria = state.value.criteria
        val before = state.value.selectedItems
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val outcome = editor.applySelection(action, before, criteria)
            state.update {
                var ready = it.copy(busy = false, selection = it.selection - outcome.completed,
                    rangeAnchor = it.rangeAnchor?.takeUnless { anchor -> anchor.novelId in outcome.completed })
                val receipt = outcome.receipt

                if (receipt.message != null) ready = ready.withNotice(receipt.message, receipt.undo)
                outcome.error?.let { error -> ready.withNotice(error.libraryMessage()) } ?: ready
            }

            if (outcome.error == null && state.value.filingShelfId != null) endSelection()
            changed()
        }
    }

    private fun resolveNotice(action: LibraryAction.ResolveNotice) {
        val notice = state.value.notices.firstOrNull { it.id == action.id } ?: return
        state.update { current -> current.copy(notices = current.notices - notice) }

        if (!action.undo || notice.undo.isEmpty()) return

        viewModelScope.launch {
            val failures = notice.undo.mapNotNull { editor.undo(it) }
            failures.firstOrNull()?.let { first ->
                val retry = failures.mapNotNull { it.retry }
                state.update { it.withNotice(first.message, retry, retry = true) }
            }

            changed()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                LibraryViewModel(
                    container.libraryBrowseRepository,
                    container.shelfFilingRepository,
                    container.libraryDisplayStore,
                    container.librarySnapshotStore,
                    container.libraryRepository,
                    container.progressRepository,
                )
            }
        }
    }
}
