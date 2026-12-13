// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.novelrealm.mobile.feature.library.manage

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskNavigation
import com.novelrealm.mobile.feature.library.shelves.shelfFeedback

private const val NEW_SHELF = -1L
@Composable
internal fun ShelfManager(state: LibraryUiState, navigation: LibraryTaskNavigation, onAction: (LibraryAction) -> Unit,
    modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val shelves = state.summary?.categories.orEmpty()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val delete: (ShelfRowResponse) -> Unit = { shelf ->
        if (shelf.count == 0L) onAction(LibraryAction.DeleteShelf(shelf.id, confirmedOccupied = false))
        else deleting = shelf.id
    }

    Scaffold(modifier, bars = ScaffoldBars(topBar = { scroll ->
        AppBar(stringResource(R.string.library_manage_shelves_label), options = AppBarOptions(
            navigateUp = navigation.onBack, windowInsets = WindowInsets(0), scrollBehavior = scroll))
    }, floatingActionButton = {
        ScrollFloatingActionButton(stringResource(R.string.library_shelf_add_label), Icons.Rounded.Add,
            { editing = NEW_SHELF }, listState)
    }), options = ScaffoldOptions(contentWindowInsets = WindowInsets(0))) { outer ->
        NrScreen(NrFrame.Tab(), state.shelfFeedback(onAction), Modifier.padding(outer)) { pad ->
            if (shelves.isEmpty()) EmptyScreen(stringResource(R.string.library_shelf_manager_empty),
                Modifier.padding(pad)) else {
                ReorderableShelves(ShelfList(shelves, state.writingShelf), listState, { shelf, command ->
                    when (command) {
                        ShelfRowCommand.Rename -> editing = shelf.id
                        ShelfRowCommand.Delete -> delete(shelf)
                        is ShelfRowCommand.Move -> {
                            val from = shelves.indexOf(shelf)

                            shelfMove(shelves, from, from + command.by)?.let(onAction)
                        }
                    }
                }, Modifier.padding(pad))
            }
        }
    }

    editing?.let { ShelfNameEditor(it.takeUnless { id -> id == NEW_SHELF }, state, onAction) { editing = null } }
    shelves.firstOrNull { it.id == deleting }?.let { shelf ->
        NrConfirmDialog(NrConfirmation(stringResource(R.string.library_shelf_delete_title),
            stringResource(R.string.library_shelf_delete_confirm, shelf.name), stringResource(R.string.common_delete),
            destructive = true), NrConfirmEvents({
            deleting = null
            onAction(LibraryAction.DeleteShelf(shelf.id, confirmedOccupied = shelf.count > 0))
        }, { deleting = null }))
    }
}
