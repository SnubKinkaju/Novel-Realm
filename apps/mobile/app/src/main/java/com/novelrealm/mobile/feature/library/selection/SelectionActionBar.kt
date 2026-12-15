// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.selection

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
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
        SelectionCommand(stringResource(R.string.library_selection_file_label), Icons.AutoMirrored.Rounded.Label,
            categories, ready),
        SelectionCommand(stringResource(R.string.common_mark_read), Icons.Rounded.DoneAll, { mark(true) }, ready),
        SelectionCommand(stringResource(R.string.common_mark_unread), Icons.Rounded.RemoveDone,
            { mark(false) }, ready),
        SelectionCommand(stringResource(R.string.migration_migrate_label), Icons.Rounded.SwapCalls,
            { send(LibraryAction.Migrate(state.selectedItems.map { it.novel.id })) }, ready),
        SelectionCommand(stringResource(R.string.library_selection_remove_label), Icons.Rounded.Delete, remove, ready),
    ), windowInsets = WindowInsets(0))
}
