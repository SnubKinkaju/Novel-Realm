// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.selection

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

@Composable
internal fun LibrarySelectionBar(state: LibraryUiState, categories: () -> Unit, remove: () -> Unit,
    send: (LibraryAction) -> Unit) {
    val ready = state.selectedItems.isNotEmpty() && !state.busy
    val mark = { read: Boolean ->
        send(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(state.selectedItems.map { it.novel.id }, read)))
    }

    SelectionActionBar(state.selecting, listOf(
        SelectionCommand("Définir la catégorie", Icons.AutoMirrored.Rounded.Label, categories, ready),
        SelectionCommand("Marquer comme lu", Icons.Rounded.DoneAll, { mark(true) }, ready),
        SelectionCommand("Marquer comme non lu", Icons.Rounded.RemoveDone, { mark(false) }, ready),
        SelectionCommand("Retirer de la bibliothèque", Icons.Rounded.Delete, remove, ready),
    ), windowInsets = WindowInsets(0))
}
