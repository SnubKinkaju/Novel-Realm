// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.shelves

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.mobile.feature.library.options.CheckOption
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.feature.library.selection.ShelfDraft
import com.novelrealm.mobile.feature.library.selection.selectionState

@Composable
internal fun CategoryDialog(state: LibraryUiState, close: () -> Unit, edit: () -> Unit, send: (LibraryAction) -> Unit) {
    val shelves = state.summary?.categories.orEmpty()
    var add by rememberSaveable { mutableStateOf(listOfNotNull(state.filingShelfId).toLongArray()) }
    var remove by rememberSaveable { mutableStateOf(longArrayOf()) }
    val ids = shelves.map { it.id }.toSet()
    val draft = ShelfDraft(add.filter { it in ids }, remove.filter { it in ids })
    AlertDialog(onDismissRequest = close, title = { Text("Définir la catégorie") }, text = {
        if (shelves.isEmpty()) Text("Vous n’avez pas encore de catégories.") else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                shelves.forEach { shelf ->
                    CheckOption(shelf.name, selectionState(state.selectedItems, shelf.id, draft.choiceFor(shelf.id))) {
                        val next = draft.toggle(shelf.id, state.selectedItems)
                        add = next.present.toLongArray()
                        remove = next.absent.toLongArray()
                    }
                }
            }
        }
    }, confirmButton = {
        if (shelves.isEmpty()) TextButton(edit) { Text("Modifier les catégories") } else {
            Row(Modifier.fillMaxWidth()) {
                TextButton(edit) { Text("Modifier") }
                Spacer(Modifier.weight(1f))
                TextButton(close) { Text("Annuler") }
                TextButton({
                    close()

                    draft.applyTo(state, send)
                }) { Text("Valider") }
            }
        }
    })
}

private fun ShelfDraft.applyTo(state: LibraryUiState, send: (LibraryAction) -> Unit) {
    if (present.isEmpty() && absent.isEmpty()) send(LibraryAction.EndSelection) else {
        val targets = state.selectedItems.map { SelectedEntryRequest(it.membershipVersion, it.novel.id) }
        send(LibraryAction.ApplyBatch(LibrarySelectionAction.File(targets, present, absent)))
    }
}
