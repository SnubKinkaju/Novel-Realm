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
// Modified for Novel Realm: the same commands and download confirmation as the novel page.
package com.novelrealm.mobile.feature.updates.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.ui.selection.ChapterCommands
import com.novelrealm.mobile.core.ui.selection.ChapterSelection
import com.novelrealm.mobile.core.ui.selection.ChapterSelectionBar
import com.novelrealm.mobile.core.ui.selection.SelectedChapter
import com.novelrealm.mobile.feature.updates.rows.UpdatesItem

/** [onDone] ends the selection once a command is sent. Canceling a confirmation leaves the selection intact. */
@Composable
fun UpdatesSelectionPanel(
    selected: List<UpdatesItem>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UpdatesSelectionViewModel = viewModel(factory = UpdatesSelectionViewModel.Factory),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val selection = remember(selected) {
        ChapterSelection(selected.map { item ->
            val update = item.update

            SelectedChapter(update.chapterId, update.bookmark, update.read,
                started = update.position != ChapterPosition.START,
                downloaded = item.downloadState == Download.State.DOWNLOADED,
                failed = item.downloadState == Download.State.ERROR)
        })
    }

    val send = { action: UpdatesSelectionAction ->
        viewModel.onAction(action)
        onDone()
    }

    ChapterSelectionBar(selection, ChapterCommands(
        onBookmark = { add ->
            val ids = if (add) selection.unbookmarked else selection.ids

            send(UpdatesSelectionAction.Bookmark(ids, add))
        },
        onMarkRead = { send(UpdatesSelectionAction.MarkRead(selection.ids, it)) },
        onDownload = { send(UpdatesSelectionAction.Download(selection.missing, selection.retry)) },
        onDelete = { send(UpdatesSelectionAction.Delete(it)) },
    ), modifier, enabled = !ui.writing)
}
