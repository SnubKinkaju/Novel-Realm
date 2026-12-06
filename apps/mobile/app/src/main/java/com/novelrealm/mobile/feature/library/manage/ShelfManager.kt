// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.novelrealm.mobile.feature.library.manage

import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldOptions
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.shelves.LibraryTaskNavigation
import com.novelrealm.mobile.feature.library.shelves.shelfFeedback

private const val NEW_SHELF = -1L
private const val EMPTY_CATEGORIES = "Vous n’avez aucune catégorie. Appuyez sur le bouton « + » " +
    "pour en créer une afin d’organiser votre bibliothèque."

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
        AppBar("Modifier les catégories", options = AppBarOptions(navigateUp = navigation.onBack, windowInsets =
            WindowInsets(0), scrollBehavior = scroll))
    }, floatingActionButton = {
        ScrollFloatingActionButton("Ajouter", Icons.Rounded.Add, { editing = NEW_SHELF }, listState)
    }), options = ScaffoldOptions(contentWindowInsets = WindowInsets(0))) { outer ->
        NrScreen(NrFrame.Tab(), state.shelfFeedback(onAction), Modifier.padding(outer)) { pad ->
            if (shelves.isEmpty()) EmptyScreen(EMPTY_CATEGORIES, Modifier.padding(pad)) else {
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
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Supprimer la catégorie") },
            text = { Text("Supprimer « ${shelf.name} » ?") },
            dismissButton = { TextButton({ deleting = null }) { Text("Annuler") } }, confirmButton = {
                TextButton({
                    deleting = null
                    onAction(LibraryAction.DeleteShelf(shelf.id, confirmedOccupied = shelf.count > 0))
                }) { Text("Supprimer") }
            })
    }
}
