// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.updates.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndicator
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.novel.chapterDisplayTitle
import com.novelrealm.mobile.feature.updates.rows.UpdatesItem
import com.novelrealm.mobile.R

private val RowHeight = 56.dp
private val CoverInset = 6.dp
private val DotSize = 8.dp
private val BookmarkSize = 14.dp

/** The updates by day of publication, newest first, under Mihon's « Aujourd'hui », « Hier » or the date. */
@Composable
internal fun UpdatesList(items: List<UpdatesItem>, selecting: Boolean, list: LazyListState,
    onAction: (UpdatesAction) -> Unit) {
    val localDay = rememberLocalDay()

    VerticalFastScroller(list, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            items(items, key = { it.key }, contentType = { if (it is UpdatesItem.Day) "day" else "update" }) { item ->
                when (item) {
                    is UpdatesItem.Day -> ListGroupHeader(relativeDayLabel(item.publishedAt, localDay).resolve(),
                        Modifier.animateItem())
                    is UpdatesItem.Update -> UpdatesRow(item, selecting, onAction, Modifier.animateItem())
                }
            }
        }
    }
}

/**
 * An update as Mihon's UpdatesUiItem: the square cover, which opens the novel, the title of the novel, the unread dot,
 * the bookmark and the chapter, then its download. A tap reads it, a long press selects it.
 */
@Composable
private fun UpdatesRow(item: UpdatesItem.Update, selecting: Boolean, onAction: (UpdatesAction) -> Unit,
    modifier: Modifier = Modifier) {
    val entry = item.entry
    val selected = item.selected
    val haptics = rememberNrHaptics()
    val colors = MaterialTheme.colorScheme
    val alpha = if (entry.read) ContentAlpha.DISABLED else 1f

    Row(modifier.background(if (selected) colors.secondaryContainer else colors.background)
        .combinedClickable(onLongClick = {
            haptics.longPress()
            onAction(UpdatesAction.Select(entry.chapterId, extend = selecting))
        }) {
            onAction(if (selecting) UpdatesAction.Select(entry.chapterId)
                else UpdatesAction.OpenChapter(entry.novelId, entry.chapterId))
        }.height(RowHeight).padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically) {
        NovelCover(entry.novelCoverImageUrl, null, Modifier.padding(vertical = CoverInset).fillMaxHeight()
            .aspectRatio(COVER_RATIO_SQUARE).clip(MaterialTheme.shapes.extraSmall)
            .clickable(enabled = !selecting, role = Role.Button,
                onClickLabel = stringResource(R.string.common_open_novel)) {
                onAction(UpdatesAction.OpenNovel(entry.novelId))
            }, CoverFrame(COVER_RATIO_SQUARE, MaterialTheme.shapes.extraSmall, artworkKey = entry.novelId.toString()))

        Column(Modifier.padding(horizontal = MaterialTheme.padding.medium).weight(1f)) {
            Text(entry.novelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface.copy(alpha = alpha))
            UpdateChapterLine(entry, alpha)
        }

        ChapterDownloadIndicator(item.download, !selecting, {
            onAction(UpdatesAction.Download(entry.chapterId, it))
        }, Modifier.padding(start = MaterialTheme.padding.extraSmall))
    }
}

@Composable
private fun UpdateChapterLine(entry: UpdateEntryResponse, alpha: Float) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!entry.read) {
            Icon(Icons.Filled.Circle, stringResource(R.string.common_unread_state),
                Modifier.padding(end = MaterialTheme.padding.extraSmall)
                .size(DotSize), tint = colors.primary)
        }

        if (entry.bookmarked) {
            Icon(Icons.Filled.Bookmark, stringResource(R.string.updates_bookmarked_state),
                Modifier.padding(end = 2.dp).size(BookmarkSize),
                tint = colors.primary)
        }

        Text(entry.chapterLabel.resolve(), Modifier.weight(1f, fill = false), maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = style, color = colors.onSurface.copy(alpha = alpha))

        if (!entry.read && entry.scrollPosition > 0) {
            Text(stringResource(R.string.updates_progress_label, entry.scrollPosition), maxLines = 1, style = style,
                color = colors.onSurface.copy(alpha = ContentAlpha.DISABLED))
        }
    }
}

private val UpdateEntryResponse.chapterLabel: UiText
    get() = chapterDisplayTitle(chapterTitle, chapterNumber)
