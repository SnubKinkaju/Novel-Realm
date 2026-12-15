// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndicator
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.novel.chapterCountLabel
import com.novelrealm.mobile.core.ui.novel.displayTitle
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

private const val COMPLETE_PERCENT = 100

/**
 * The date a row shows, Mihon's upload date: when the source published the chapter, else when the server learnt of
 * it, the day a member first read the novel for a source that gives no date.
 */
internal val ChapterResponse.shownDate: String get() = publishedAt ?: createdAt

data class ChapterRowUiState(
    val chapter: ChapterResponse,
    val progress: ChapterProgress?,
    val bookmarked: Boolean,
    val selected: Boolean,
    val selectionActive: Boolean = false,
    val numberOnly: Boolean = false,
    val swipes: ChapterSwipeMode = ChapterSwipeMode.STANDARD,
    val dateLabel: String? = null,
    /** The download of the chapter; null where the page shows none. */
    val download: ChapterDownloadIndication? = null,
) {
    val read: Boolean get() = progress?.read == true
    val startedPercent get() = progress?.scrollPosition?.takeIf { !read && it in 1 until COMPLETE_PERCENT }

    internal val listTitle: UiText get() = if (numberOnly) {
        UiText.Resource(R.string.common_chapter_number, listOf(chapter.chapterNumber))
    } else chapter.displayTitle
}

@Composable
internal fun ChapterRow(row: ChapterRowUiState, onAction: (NovelDetailAction) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberNrHaptics()
    val readLabel = stringResource(if (row.read) R.string.novel_chapter_read_state else R.string.common_unread_state)
    val bookmarkLabel = stringResource(R.string.novel_chapter_bookmarked_state)
    val startedPercent = row.startedPercent
    val clickLabel = stringResource(if (row.selectionActive) R.string.common_select
        else R.string.novel_read_chapter_description)
    val longClickLabel = stringResource(if (row.selectionActive) R.string.novel_select_through_description
        else R.string.common_select)
    val progressLabel = startedPercent?.let { stringResource(R.string.novel_chapter_progress_state, it) }
    val stateParts = listOfNotNull(readLabel, bookmarkLabel.takeIf { row.bookmarked }, progressLabel).joinToString(", ")
    val input = modifier.combinedClickable(role = Role.Button,
        onClickLabel = clickLabel,
        onClick = { onAction(NovelDetailAction.OpenChapter(row.chapter.id)) },
        onLongClickLabel = longClickLabel,
        onLongClick = {
            haptics.longPress()
            onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.ExtendTo(row.chapter.id)))
        }).semantics {
            stateDescription = stateParts

            if (row.selectionActive) selected = row.selected
        }

    ChapterSwipeBox(row, onAction, input)
}

@Composable
internal fun ChapterLine(row: ChapterRowUiState, onDownload: (ChapterDownloadTap) -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val background = if (row.selected) colors.secondaryContainer else colors.background
    Row(Modifier.fillMaxWidth().background(background).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (row.bookmarked) Icon(Icons.Filled.Bookmark, null, Modifier.size(18.dp), tint = colors.primary)
                Text(row.listTitle.resolve(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface.copy(alpha = if (row.read) ContentAlpha.DISABLED else 1f))
            }

            ChapterSubtitle(row)
        }

        row.download?.let { status ->
            ChapterDownloadIndicator(status, !row.selectionActive, onDownload, Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
private fun ChapterSubtitle(row: ChapterRowUiState) {
    val color = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.bodySmall
    Row(verticalAlignment = Alignment.CenterVertically) {
        val dateColor = color.copy(alpha = if (row.read) ContentAlpha.DISABLED else ContentAlpha.SECONDARY)
        Text(row.dateLabel ?: relativeDayLabel(row.chapter.shownDate).resolve(), style = style, color = dateColor)
        row.startedPercent?.let {
            Text(stringResource(R.string.novel_chapter_progress_short, it), style = style,
                color = color.copy(alpha = ContentAlpha.DISABLED))
        }
    }
}

data class ChapterListSummary(val shown: Int, val total: Int, val filtered: Boolean,
    val ascending: Boolean, val failed: Boolean) {
    val countLabel: UiText get() = chapterCountLabel(total, shown.takeIf { filtered })
}
