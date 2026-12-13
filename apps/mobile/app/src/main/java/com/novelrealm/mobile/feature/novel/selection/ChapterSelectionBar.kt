// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.novel.selection

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.core.designsystem.selection.SelectionActionBar
import com.novelrealm.mobile.core.designsystem.selection.SelectionCommand
import com.novelrealm.mobile.feature.novel.page.usesTwoNovelPanes
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.download.ChapterDownloadRequest
import com.novelrealm.mobile.R

@Composable
internal fun ChapterSelectionBar(summary: SelectionSummary, onAction: (NovelDetailAction) -> Unit) {
    val placement = if (usesTwoNovelPanes()) {
        Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).fillMaxWidth(0.5f)
    } else Modifier

    SelectionActionBar(summary.count > 0, summary.commands(onAction), placement)
}

@Composable
private fun SelectionSummary.commands(send: (NovelDetailAction) -> Unit) = listOfNotNull(
    SelectionCommand(stringResource(R.string.novel_bookmark_chapter_label), Icons.Outlined.BookmarkAdd,
        { send(NovelDetailAction.BookmarkSelected(true)) }).takeIf { !allBookmarked },
    SelectionCommand(stringResource(R.string.novel_remove_bookmark_label), Icons.Outlined.BookmarkRemove,
        { send(NovelDetailAction.BookmarkSelected(false)) }).takeIf { anyBookmarked },
    SelectionCommand(stringResource(R.string.common_mark_read), Icons.Outlined.DoneAll,
        { send(NovelDetailAction.MarkSelectedRead(true)) }).takeIf { anyUnread },
    SelectionCommand(stringResource(R.string.common_mark_unread), Icons.Outlined.RemoveDone,
        { send(NovelDetailAction.MarkSelectedRead(false)) }).takeIf { anyRead },
    SelectionCommand(stringResource(R.string.novel_mark_previous_as_read_label),
        Icons.AutoMirrored.Outlined.PlaylistAddCheck,
        { send(NovelDetailAction.MarkPreviousAsRead) }).takeIf { count == 1 },
    SelectionCommand(stringResource(R.string.common_download), Icons.Outlined.Download,
        { send(NovelDetailAction.Download(ChapterDownloadRequest.Selected)) }).takeIf { anyToDownload },
    SelectionCommand(stringResource(R.string.common_delete), Icons.Outlined.Delete,
        { send(NovelDetailAction.Download(ChapterDownloadRequest.DeleteSelected)) }).takeIf { anyDownloaded },
)
