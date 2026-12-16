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
// Modified for Novel Realm: the kit's SelectionActionBar, as the novel page of main drew it, in the order and under the
// conditions of SharedMangaBottomActionMenu of MangaScreen.kt; the downloads deleted without a confirmation, a chapter
// being fetched again in one tap; no download while the novel's source is missing, as Mihon's stub source.
package com.novelrealm.mobile.feature.novel.selection

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand

/**
 * Mihon's commands on the [selected] chapters, which stand at [downloads], in Mihon's order: those that would change
 * something. The bookmark comes off only when every chapter has one, and a chapter begun counts as read to unmark.
 */
@Composable
internal fun ChapterSelectionBar(selected: List<Chapter>, downloads: Map<Long, Download.State>,
    commands: SelectionCommands, modifier: Modifier = Modifier) {
    val downloaded = selected.any { downloads[it.id] == Download.State.DOWNLOADED }
    val missing = selected.any { downloads[it.id] != Download.State.DOWNLOADED }
    val allBookmarked = selected.all(Chapter::bookmark)
    val unbookmarked = selected.any { chapter -> !chapter.bookmark }
    val begun = selected.any { chapter -> chapter.read || chapter.position != ChapterPosition.START }
    val unread = selected.any { chapter -> !chapter.read }
    val actions = listOfNotNull(
        SelectionCommand(stringResource(R.string.novel_bookmark_chapter_label), Icons.Outlined.BookmarkAdd,
            { commands.onBookmark(true) }).takeIf { unbookmarked },
        SelectionCommand(stringResource(R.string.novel_remove_bookmark_label), Icons.Outlined.BookmarkRemove,
            { commands.onBookmark(false) }).takeIf { allBookmarked },
        SelectionCommand(stringResource(R.string.common_mark_read), Icons.Outlined.DoneAll,
            { commands.onMarkRead(true) }).takeIf { unread },
        SelectionCommand(stringResource(R.string.common_mark_unread), Icons.Outlined.RemoveDone,
            { commands.onMarkRead(false) }).takeIf { begun },
        SelectionCommand(stringResource(R.string.novel_mark_previous_as_read_label),
            Icons.AutoMirrored.Outlined.PlaylistAddCheck, commands.onMarkPreviousRead).takeIf { selected.size == 1 },
        commands.onDownload?.let { download ->
            SelectionCommand(stringResource(R.string.common_download), Icons.Outlined.Download, download)
        }?.takeIf { missing },
        SelectionCommand(stringResource(R.string.common_delete), Icons.Outlined.Delete, commands.onDelete)
            .takeIf { downloaded },
    )

    SelectionActionBar(selected.isNotEmpty(), actions, modifier)
}
