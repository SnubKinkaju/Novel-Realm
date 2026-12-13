// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.shelving

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.data.library.shelf.missingShelfEntry
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration
import com.novelrealm.mobile.core.ui.shelfchoice.toUiText
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.explore.catalog.displayMessage
import com.novelrealm.mobile.core.data.membership.ShelfUndo
import java.net.HttpURLConnection.HTTP_CONFLICT
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * How long the shelves a novel can be added to are kept, so that a return to Explore asks nothing; a shelf this app
 * creates or orders, or a destination it sets, drops them at once.
 */
private const val CHOICES_FRESH_MILLIS = 60_000L

internal class BrowseLibraryViewModel(private val shelves: BrowseShelfRepository) : ViewModel() {
    private val state = MutableStateFlow(BrowseLibraryUiState())
    val uiState: StateFlow<BrowseLibraryUiState> = state.asStateFlow()
    private val removed = mutableMapOf<Long, ShelfUndo>()
    private val busy = mutableSetOf<Long>()
    private var generation = 0
    private val firstRead = Mutex()
    private var known = false
    private var destinations: ShelfChoices? = null
    private var destinationsAt = 0L
    private var destinationsVersion = 0L

    fun onAction(action: BrowseLibraryAction) {
        when (action) {
            BrowseLibraryAction.Refresh -> refresh()
            BrowseLibraryAction.Dismiss -> state.update {
                if (it.picker?.saving == true) it else it.copy(picker = null)
            }
            is BrowseLibraryAction.Toggle -> toggle(action.id)
            is BrowseLibraryAction.Choose -> choose(action.shelves)
            is BrowseLibraryAction.Finish -> state.update { current ->
                current.copy(notices = current.notices.filterNot { it.id == action.key })
            }
        }
    }

    private fun refresh() {
        val before = ++generation
        viewModelScope.launch {
            val ids = shelves.ids()

            if (before == generation && busy.isEmpty() && ids is ApiResult.Success) {
                val pending = removed.filterValues { it.retrying }.keys
                removed.keys.removeAll(ids.data - pending)
                state.update { it.copy(ids = ids.data - pending) }
                known = true
            }

            val version = shelves.shelfVersion
            val age = shelves.now() - destinationsAt
            val kept = version == destinationsVersion && age < CHOICES_FRESH_MILLIS

            if (destinations == null || !kept) {
                destinations = (shelves.choices() as? ApiResult.Success)?.data
                destinationsAt = shelves.now()
                destinationsVersion = version
            }
        }
    }

    private fun toggle(id: Long) {
        if (!busy.add(id)) return
        ++generation
        viewModelScope.launch {
            if (!ensureKnown()) {
                busy.remove(id)

                return@launch
            }

            val undo = removed[id]

            when {
                undo != null -> restore(id, undo)
                id in state.value.ids -> remove(id)
                else -> chooseDestination(id)
            }

            busy.remove(id)
            ++generation
        }
    }

    private suspend fun ensureKnown() = firstRead.withLock {
        if (known) return@withLock true

        when (val result = shelves.ids()) {
            is ApiResult.Error -> {
                state.report(result)
                false
            }
            is ApiResult.Success -> {
                state.update { it.copy(ids = result.data) }
                known = true
                true
            }
        }
    }

    private suspend fun chooseDestination(id: Long) {
        when (val result = destinations?.let { ApiResult.Success(it) } ?: shelves.choices()) {
            is ApiResult.Error -> state.report(result)
            is ApiResult.Success -> {
                val choices = result.data

                if (choices.needsPicker) state.update { it.copy(picker = ShelfPicker(id, choices)) }
                else add(id, listOfNotNull(choices.defaultId))
            }
        }
    }

    private fun choose(shelves: List<Long>) {
        val target = state.value.picker ?: return

        if (!busy.add(target.book)) return
        state.update { it.copy(picker = target.copy(saving = true)) }
        ++generation
        viewModelScope.launch {
            add(target.book, shelves)
            state.update { it.copy(picker = null) }
            busy.remove(target.book)
            ++generation
        }
    }

    private suspend fun add(id: Long, shelfIds: List<Long>) {
        state.mark(id, true)

        val result = shelves.add(id, shelfIds)

        if (result is ApiResult.Error) {
            state.mark(id, false)
            destinations = null
            state.report(result)
        }
    }

    private suspend fun remove(id: Long) {
        when (val result = shelves.remove(id)) {
            is ApiResult.Success -> {
                removed[id] = result.data
                state.mark(id, false)
            }
            is ApiResult.Error -> reportFailure(id, result)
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
                refreshMembership(id)
                state.notice(NrNotice(UUID.randomUUID().toString(), result.toUiText()))
            }
            is ShelfRestoration.Failure -> {
                if (result.error.code == HTTP_CONFLICT) removed.remove(id)
                else removed[id]?.let { removed[id] = it.copy(retrying = true) }
                reportFailure(id, result.error)
            }
        }
    }

    private suspend fun reportFailure(id: Long, result: ApiResult.Error) {
        if (result.code == HTTP_CONFLICT) {
            refreshMembership(id)
            state.notice(NrNotice(UUID.randomUUID().toString(), result.toUiText()))
        } else state.report(result)
    }

    private suspend fun refreshMembership(id: Long) {
        when (val entry = shelves.entry(id)) {
            is ApiResult.Success -> state.mark(id, true)
            is ApiResult.Error -> if (entry.missingShelfEntry) state.mark(id, false)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = appContainer()
                BrowseLibraryViewModel(BrowseShelfRepository(app.shelfFilingRepository, app.libraryRepository,
                    app.libraryBrowseRepository))
            }
        }
    }
}

private fun MutableStateFlow<BrowseLibraryUiState>.mark(id: Long, added: Boolean) {
    update { it.copy(ids = if (added) it.ids + id else it.ids - id) }
}

private fun MutableStateFlow<BrowseLibraryUiState>.notice(item: NrNotice) =
    update { it.copy(notices = it.notices + item) }

private fun MutableStateFlow<BrowseLibraryUiState>.report(error: ApiResult.Error) =
    notice(NrNotice(UUID.randomUUID().toString(), error.displayMessage()))
