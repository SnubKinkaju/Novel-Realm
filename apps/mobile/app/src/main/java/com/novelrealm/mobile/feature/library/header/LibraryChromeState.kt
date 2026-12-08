package com.novelrealm.mobile.feature.library.header

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.feature.library.browse.PageEvent
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

@Stable
internal class LibraryChromeState(private val haptics: NrHaptics) {
    var searching by mutableStateOf(false)
    var query by mutableStateOf("")

    fun closeSearch(state: LibraryUiState, send: (LibraryAction) -> Unit) {
        searching = false
        query = ""

        if (state.criteria.query.isNotEmpty()) send(LibraryAction.Browse(state.criteria.copy(query = "")))
    }

    fun onPage(event: PageEvent, state: LibraryUiState, send: (LibraryAction) -> Unit) {
        when (event) {
            is PageEvent.Press -> send(pressAction(event.id, state))
            is PageEvent.Hold -> send(LibraryAction.Select(event.id, range = true))
            is PageEvent.Resume -> send(LibraryAction.OpenChapter(event.novelId, event.chapterId))
            is PageEvent.Visible -> send(LibraryAction.VisibleCovers(event.ids))
            PageEvent.Explore -> send(LibraryAction.OpenExplore)
            PageEvent.LoadMore -> send(LibraryAction.LoadMore)
        }
    }

    private fun pressAction(id: Long, state: LibraryUiState): LibraryAction {
        if (!state.selecting) return LibraryAction.OpenNovel(id)

        haptics.tick()

        return LibraryAction.Select(id)
    }
}

@Composable
internal fun rememberLibraryChromeState(): LibraryChromeState {
    val haptics = rememberNrHaptics()
    val saver = listSaver<LibraryChromeState, Any>(
        save = { listOf(it.searching, it.query) },
        restore = { values -> LibraryChromeState(haptics).apply {
            searching = values.getOrNull(0) as? Boolean ?: false

            query = (values.getOrNull(1) as? String).orEmpty()
        } },
    )

    return rememberSaveable(saver = saver) { LibraryChromeState(haptics) }
}
