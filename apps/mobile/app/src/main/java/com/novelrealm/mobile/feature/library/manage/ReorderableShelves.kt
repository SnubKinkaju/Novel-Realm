// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.designsystem.reorder.reorderHandle
import com.novelrealm.mobile.core.designsystem.reorder.reorderableItem
import com.novelrealm.mobile.core.designsystem.reorder.rememberNrReorderState
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.library.overview.LibraryAction

@Composable
internal fun ReorderableShelves(list: ShelfList, listState: LazyListState,
    onCommand: (ShelfRowResponse, ShelfRowCommand) -> Unit, modifier: Modifier = Modifier) {
    val reorder = rememberNrReorderState(list.shelves, listState, ShelfRowResponse::id) { from, to ->
        list.shelves.getOrNull(from)?.let { onCommand(it, ShelfRowCommand.Move(to - from)) }
    }

    LazyColumn(modifier.fillMaxSize(), state = listState,
        contentPadding = PaddingValues(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        itemsIndexed(reorder.items, key = { _, shelf -> shelf.id }) { index, shelf ->
            val model = ShelfRowModel(shelf, index, reorder.items.size, lifted = reorder.dragged == shelf.id)

            ShelfRow(model, { onCommand(shelf, it) }, Modifier.reorderableItem(this, reorder, shelf.id),
                Modifier.reorderHandle(reorder, shelf.id, enabled = !list.busy))
        }
    }
}

internal data class ShelfList(val shelves: List<ShelfRowResponse>, val busy: Boolean)

/** The shelf dropped at [to] takes the place of the one that sat there before the drag. */
internal fun shelfMove(shelves: List<ShelfRowResponse>, from: Int, to: Int): LibraryAction.MoveShelf? {
    val shelf = shelves.getOrNull(from)
    val target = shelves.getOrNull(to)?.takeIf { from != to }

    return if (shelf == null || target == null) null else LibraryAction.MoveShelf(shelf.id, target.id)
}
