package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.runtime.Composable
import androidx.compose.ui.state.ToggleableState
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoiceDialog
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfDraft
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction

@Composable
internal fun CategoryDialog(state: LibraryUiState, close: () -> Unit, edit: () -> Unit, send: (LibraryAction) -> Unit) {
    ShelfChoiceDialog(state.categoryChoice(), onConfirm = { draft ->
        close()

        draft.applyTo(state, send)
    }, onDismiss = close, onManage = edit)
}

private fun LibraryUiState.categoryChoice(): ShelfChoice {
    val shelves = summary?.categories.orEmpty()
    val states = shelves.associate { it.id to shelfState(selectedItems, it.id) }

    return ShelfChoice(shelves, states.filterValues { it == ToggleableState.On }.keys, enabled = true,
        partialIds = states.filterValues { it == ToggleableState.Indeterminate }.keys,
        added = setOfNotNull(filingShelfId))
}

internal fun shelfState(items: List<LibraryItemResponse>, id: Long): ToggleableState =
    when (items.count { id in it.categoryIds }) {
        0 -> ToggleableState.Off
        items.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

private fun ShelfDraft.applyTo(state: LibraryUiState, send: (LibraryAction) -> Unit) {
    if (present.isEmpty() && absent.isEmpty()) send(LibraryAction.EndSelection) else {
        val targets = state.selectedItems.map { SelectedEntryRequest(it.membershipVersion, it.novel.id) }
        send(LibraryAction.ApplyBatch(LibrarySelectionAction.File(targets, present, absent)))
    }
}
