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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand

/** Mihon's actions on a selection of the library: categories, read marks, migration, and removal. */
internal data class LibrarySelectionCommands(
    val changeCategories: () -> Unit,
    val markRead: (Boolean) -> Unit,
    val migrate: () -> Unit,
    val remove: () -> Unit,
)

@Composable
internal fun LibrarySelectionBar(visible: Boolean, commands: LibrarySelectionCommands, modifier: Modifier = Modifier) {
    SelectionActionBar(visible, listOf(
        SelectionCommand(stringResource(R.string.library_selection_file_label), Icons.AutoMirrored.Rounded.Label,
            commands.changeCategories),
        SelectionCommand(stringResource(R.string.common_mark_read), Icons.Rounded.DoneAll, { commands.markRead(true) }),
        SelectionCommand(stringResource(R.string.common_mark_unread), Icons.Rounded.RemoveDone,
            { commands.markRead(false) }),
        SelectionCommand(stringResource(R.string.migration_migrate_label), Icons.Rounded.SwapCalls, commands.migrate),
        SelectionCommand(stringResource(R.string.library_selection_remove_label), Icons.Rounded.Delete,
            commands.remove),
    ), modifier, windowInsets = WindowInsets(0))
}
