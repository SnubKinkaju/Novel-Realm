// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/components/
// MangaBottomActionMenu.kt.
// Modified for Novel Realm: shared eligibility rules for Recents and the novel page, with a confirmation scoped
// to the chapters already downloaded. Only a novel page can mark earlier chapters read.
package com.novelrealm.mobile.core.ui.selection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmDialog
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmEvents
import com.novelrealm.mobile.core.designsystem.dialog.NrConfirmation
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand

@Composable
internal fun ChapterSelectionBar(selection: ChapterSelection, commands: ChapterCommands, modifier: Modifier = Modifier,
    enabled: Boolean = true) {
    val downloaded = selection.downloaded
    var confirming by remember(downloaded) { mutableStateOf(false) }
    val actions = chapterCommands(selection, commands, enabled) { confirming = true }

    SelectionActionBar(selection.ids.isNotEmpty(), actions, modifier)

    if (confirming && downloaded.isNotEmpty()) {
        val prompt = NrConfirmation(
            pluralStringResource(R.plurals.chapter_delete_downloads_title, downloaded.size, downloaded.size),
            stringResource(R.string.settings_delete_downloads_warning),
            stringResource(R.string.common_delete),
            destructive = true,
            enabled = enabled,
        )

        NrConfirmDialog(prompt, NrConfirmEvents(onConfirm = {
            confirming = false
            commands.onDelete(downloaded)
        }, onCancel = { confirming = false }))
    }
}

@Composable
private fun chapterCommands(selection: ChapterSelection, commands: ChapterCommands, enabled: Boolean,
    askDelete: () -> Unit): List<SelectionCommand> {
    if (selection.ids.isEmpty()) return emptyList()

    val bookmark = if (selection.unbookmarked.isNotEmpty()) {
        SelectionCommand(stringResource(R.string.novel_bookmark_chapter_label), Icons.Outlined.BookmarkAdd,
            { commands.onBookmark(true) }, enabled)
    } else {
        SelectionCommand(stringResource(R.string.novel_remove_bookmark_label), Icons.Outlined.BookmarkRemove,
            { commands.onBookmark(false) }, enabled)
    }

    return listOfNotNull(
        bookmark,
        SelectionCommand(stringResource(R.string.common_mark_read), Icons.Outlined.DoneAll,
            { commands.onMarkRead(true) }, enabled).takeIf { selection.canMarkRead },
        SelectionCommand(stringResource(R.string.common_mark_unread), Icons.Outlined.RemoveDone,
            { commands.onMarkRead(false) }, enabled).takeIf { selection.canMarkUnread },
        commands.onMarkPreviousRead?.let { previous ->
            SelectionCommand(stringResource(R.string.novel_mark_previous_as_read_label),
                Icons.AutoMirrored.Outlined.PlaylistAddCheck, previous, enabled)
        }?.takeIf { selection.ids.size == 1 },
        commands.onDownload?.let { download ->
            SelectionCommand(stringResource(R.string.common_download), Icons.Outlined.Download, download, enabled)
        }?.takeIf { selection.missing.isNotEmpty() },
        SelectionCommand(stringResource(R.string.common_delete), Icons.Outlined.Delete, askDelete, enabled)
            .takeIf { selection.downloaded.isNotEmpty() },
    )
}
