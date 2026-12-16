// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, UpdatesBottomBar of app/src/main/java/eu/kanade/presentation/updates/
// UpdatesScreen.kt.
// Modified for Novel Realm: the kit's SelectionActionBar, with its own view model; the deletion of the downloads
// without a confirmation, a download being fetched again in one tap.
package com.novelrealm.mobile.feature.updates.selection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.feature.updates.rows.UpdatesItem

/**
 * Mihon's bar under a selection of Updates: each action shows only when it changes a chapter selected. [onDone] ends
 * the selection once an action is sent; its write goes on.
 */
@Composable
fun UpdatesSelectionPanel(
    selected: List<UpdatesItem>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UpdatesSelectionViewModel = viewModel(factory = UpdatesSelectionViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val send = { action: UpdatesSelectionAction ->
        viewModel.onAction(action)
        onDone()
    }

    SelectionActionBar(selected.isNotEmpty(), selectionCommands(selected, !ui.writing, send), modifier)
}

@Composable
private fun selectionCommands(items: List<UpdatesItem>, enabled: Boolean,
    send: (UpdatesSelectionAction) -> Unit): List<SelectionCommand> {
    val selected = items.map { it.update }
    val bookmark = stringResource(R.string.novel_bookmark_chapter_label)
    val removeBookmark = stringResource(R.string.novel_remove_bookmark_label)
    val markRead = stringResource(R.string.common_mark_read)
    val markUnread = stringResource(R.string.common_mark_unread)
    val ids = selected.map { it.chapterId }
    val downloads = downloadCommands(items, enabled, send)

    return buildList {
        if (selected.any { !it.bookmark }) {
            add(SelectionCommand(bookmark, Icons.Outlined.BookmarkAdd, {
                send(UpdatesSelectionAction.Bookmark(selected.filterNot { it.bookmark }.map { it.chapterId }, true))
            }, enabled))
        }

        if (selected.all { it.bookmark }) {
            add(SelectionCommand(removeBookmark, Icons.Outlined.BookmarkRemove, {
                send(UpdatesSelectionAction.Bookmark(ids, false))
            }, enabled))
        }

        if (selected.any { !it.read }) {
            add(SelectionCommand(markRead, Icons.Outlined.DoneAll, {
                send(UpdatesSelectionAction.MarkRead(ids, true))
            }, enabled))
        }

        if (selected.any { it.read || it.position != ChapterPosition.START }) {
            add(SelectionCommand(markUnread, Icons.Outlined.RemoveDone, {
                send(UpdatesSelectionAction.MarkRead(ids, false))
            }, enabled))
        }

        addAll(downloads)
    }
}

/** Mihon's Download while a chapter selected is not on the device, and Delete while one is. */
@Composable
private fun downloadCommands(items: List<UpdatesItem>, enabled: Boolean,
    send: (UpdatesSelectionAction) -> Unit): List<SelectionCommand> {
    val download = stringResource(R.string.common_download)
    val delete = stringResource(R.string.common_delete)
    val downloaded = items.filter { it.downloadState == Download.State.DOWNLOADED }.map { it.update.chapterId }
    val missing = items.filter { it.downloadState != Download.State.DOWNLOADED }

    return buildList {
        if (missing.isNotEmpty()) {
            add(SelectionCommand(download, Icons.Outlined.Download, {
                send(UpdatesSelectionAction.Download(missing.map { it.update.chapterId },
                    retry = missing.any { it.downloadState == Download.State.ERROR }))
            }, enabled))
        }

        if (downloaded.isNotEmpty()) {
            add(SelectionCommand(delete, Icons.Outlined.Delete, { send(UpdatesSelectionAction.Delete(downloaded)) },
                enabled))
        }
    }
}
