// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.library.selection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionPlacement
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.download.DownloadAmount

internal data class LibrarySelectionCommands(
    val changeCategories: () -> Unit,
    val markRead: (Boolean) -> Unit,
    val download: (DownloadAmount) -> Unit,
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
        SelectionCommand(stringResource(R.string.common_download), Icons.Rounded.Download, {}, menu =
            DownloadAmount.entries.filterNot { it == DownloadAmount.CUSTOM || it == DownloadAmount.ALL }.map { amount ->
                NrMenuItemSpec(amount.label.resolve(), { commands.download(amount) })
            }),
        SelectionCommand(stringResource(R.string.common_more_options_description), Icons.Rounded.MoreVert, {},
            menu = listOf(
                NrMenuItemSpec(stringResource(R.string.migration_migrate_label), commands.migrate,
                    Icons.Rounded.SwapCalls),
                NrMenuItemSpec(stringResource(R.string.common_delete), commands.remove, Icons.Rounded.Delete,
                    destructive = true),
            )),
    ), modifier, placement = SelectionPlacement.ReplacingNavigation)
}
