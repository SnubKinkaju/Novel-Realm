// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.shelving

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.membership.ShelfUndo
import com.novelrealm.mobile.core.data.sheetreport.KnownNovel
import com.novelrealm.mobile.core.data.sheetreport.SheetLookupRepository
import com.novelrealm.mobile.core.data.sheetreport.ShelfChoices
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration
import com.novelrealm.mobile.core.ui.shelfchoice.toUiText
import com.novelrealm.mobile.core.ui.siteerror.siteErrorText
import com.novelrealm.mobile.di.appContainer
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * How long the shelves a novel can be added to are kept, so that a return to Explore asks nothing; a shelf this app
 * creates or orders, or a destination it sets, drops them at once.
 */
private const val CHOICES_FRESH_MILLIS = 60_000L

private const val HTTP_TOO_MANY_REQUESTS = 429

/**
 * Mihon's library in a browse: the novels the server knows show their place, and a long press adds a novel to the
 * library, its sheet reported first, or removes it, with no question since a second long press puts it back as it was.
 */
internal class BrowseLibraryViewModel(
    private val shelves: BrowseShelfRepository,
    private val lookup: SheetLookupRepository,
) : ViewModel() {
    private val state = MutableStateFlow(BrowseLibraryUiState())
    val uiState: StateFlow<BrowseLibraryUiState> = state.asStateFlow()
    private val removed = mutableMapOf<Long, ShelfUndo>()
    private var known = false
    private var destinations: ShelfChoices? = null
    private var destinationsAt = 0L
    private var destinationsVersion = 0L

    init {
        viewModelScope.launch { lookup.known.collect { pages -> state.update { it.copy(known = pages) } } }
    }

    fun onAction(action: BrowseLibraryAction) {
        when (action) {
            BrowseLibraryAction.Refresh -> refresh()
            is BrowseLibraryAction.LookUp -> lookup.lookUp(action.pages)
            is BrowseLibraryAction.Hold -> hold(action.page, action.novel)
            is BrowseLibraryAction.Choose -> choose(action.shelves)
            BrowseLibraryAction.Dismiss ->
                state.update { if (it.picker?.saving == true) it else it.copy(picker = null) }
            is BrowseLibraryAction.Finish -> state.update { current ->
                current.copy(notices = current.notices.filterNot { it.id == action.key })
            }
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            readIds()

            val version = shelves.shelfVersion
            val kept = version == destinationsVersion && shelves.now() - destinationsAt < CHOICES_FRESH_MILLIS

            if (destinations == null || !kept) {
                destinations = (shelves.choices() as? ApiResult.Success)?.data
                destinationsAt = shelves.now()
                destinationsVersion = version
            }
        }
    }

    /** Reads the novels of the library, kept unless a novel other than [holding] is being added or removed. */
    private suspend fun readIds(holding: SourcePage? = null): Boolean = when (val ids = shelves.ids()) {
        is ApiResult.Error -> false.also { if (!known) notice(ids.toUiText()) }
        is ApiResult.Success -> {
            if ((state.value.busy - setOfNotNull(holding)).isEmpty()) {
                val pending = removed.filterValues { it.retrying }.keys

                removed.keys.removeAll(ids.data - pending)
                state.update { it.copy(ids = ids.data - pending) }
            }

            known = true
            true
        }
    }

    private fun hold(page: SourcePage, novel: SNovel) {
        if (page in state.value.busy) return

        state.update { it.copy(busy = it.busy + page) }
        viewModelScope.launch {
            if (known || readIds(page)) {
                val server = state.value.known[page] ?: lookup.lookUpNow(page)
                val undo = server?.let { removed[it.novelId] }

                when {
                    server != null && undo != null -> restore(server.novelId, undo)
                    server != null && server.novelId in state.value.ids -> remove(server.novelId)
                    else -> chooseDestination(page, novel, server)
                }
            }

            state.update { it.copy(busy = it.busy - page) }
        }
    }

    private suspend fun chooseDestination(page: SourcePage, novel: SNovel, server: KnownNovel?) {
        when (val result = destinations?.let { ApiResult.Success(it) } ?: shelves.choices()) {
            is ApiResult.Error -> notice(result.toUiText())
            is ApiResult.Success -> {
                val choices = result.data

                if (choices.needsPicker) state.update { it.copy(picker = ShelfPicker(page, novel, choices)) }
                else add(page, novel, server, listOfNotNull(choices.defaultId))
            }
        }
    }

    private fun choose(chosen: List<Long>) {
        val target = state.value.picker?.takeUnless { it.saving } ?: return

        state.update { it.copy(picker = target.copy(saving = true), busy = it.busy + target.page) }
        viewModelScope.launch {
            add(target.page, target.novel, state.value.known[target.page], chosen)
            state.update { it.copy(picker = null, busy = it.busy - target.page) }
        }
    }

    private suspend fun add(page: SourcePage, novel: SNovel, server: KnownNovel?, shelfIds: List<Long>) {
        val sheet = server?.let { ReportedSheet(it.novelId, it.editionId) } ?: reported(page, novel) ?: return

        state.mark(sheet.novelId, true)

        val result = shelves.add(sheet, shelfIds)

        if (result is ApiResult.Error) {
            state.mark(sheet.novelId, false)
            destinations = null
            notice(result.toUiText())
        }
    }

    private suspend fun reported(page: SourcePage, novel: SNovel): ReportedSheet? =
        when (val held = shelves.report(page, novel)) {
            is HeldSheet.Reported -> held.sheet
            is HeldSheet.SiteFailed -> null.also { notice(siteErrorText(held.error)) }
            HeldSheet.SourceGone -> null.also { notice(UiText.Resource(R.string.explore_source_missing_message)) }
            is HeldSheet.NotSent -> null.also { notice(held.message()) }
        }

    private suspend fun remove(id: Long) {
        when (val result = shelves.remove(id)) {
            is ApiResult.Success -> {
                removed[id] = result.data
                state.mark(id, false)
            }
            is ApiResult.Error -> notice(result.toUiText())
        }
    }

    private suspend fun restore(id: Long, undo: ShelfUndo) {
        when (val result = shelves.undoWriter.restore(id, undo) { placed -> removed[id] = undo.copy(after = placed) }) {
            is ShelfRestoration.Restored -> {
                removed.remove(id)
                state.mark(id, true)
            }
            is ShelfRestoration.Conflict -> {
                removed.remove(id)
                shelves.inLibrary(id)?.let { kept -> state.mark(id, kept) }
                notice(result.toUiText())
            }
            is ShelfRestoration.Failure -> {
                removed[id] = undo.copy(retrying = true)
                notice(result.error.toUiText())
            }
        }
    }

    private fun notice(message: UiText) =
        state.update { it.copy(notices = it.notices + NrNotice(UUID.randomUUID().toString(), message)) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = appContainer()
                val shelves = BrowseShelfRepository(app.sourceNovelRepository, app.sheetFirstUse,
                    app.shelfFilingRepository, app.libraryRepository, app.libraryBrowseRepository)

                BrowseLibraryViewModel(shelves, app.sheetLookup)
            }
        }
    }
}

/** A report kept for later says so, unless the server asked to wait, which says how long. */
private fun HeldSheet.NotSent.message(): UiText =
    if (waiting && error.code != HTTP_TOO_MANY_REQUESTS) UiText.Resource(R.string.common_report_waiting_message)
    else error.toUiText()

private fun MutableStateFlow<BrowseLibraryUiState>.mark(id: Long, added: Boolean) {
    update { it.copy(ids = if (added) it.ids + id else it.ids - id) }
}
