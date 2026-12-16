// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/updates/UpdatesUiItem.kt.
// Modified for Novel Realm: manga renamed novel; drawn with the design kit and the row of main's UpdatesList; the
// progress as the share of the chapter read rather than a page; the taps reported as one UpdatesRowTap.
package com.novelrealm.mobile.feature.updates.rows

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.download.listing.downloadIndication
import com.novelrealm.mobile.core.data.novel.fetchable
import com.novelrealm.mobile.core.data.updates.UpdatesWithRelations
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndicator
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import java.time.Instant

private val RowHeight = 56.dp
private val CoverInset = 6.dp
private val DotSize = 8.dp
private val BookmarkSize = 14.dp
private const val BLOCK_OFFSET_SCALE = 10_000.0
private const val PERCENT = 100

/** A tap on a row of Updates. */
sealed interface UpdatesRowTap {
    data class Open(val update: UpdatesWithRelations) : UpdatesRowTap
    data class Cover(val novelId: Long) : UpdatesRowTap

    /** [selected] is what the row becomes; a long press selects the rows between it and the selection. */
    data class Select(val chapterId: Long, val selected: Boolean, val fromLongPress: Boolean) : UpdatesRowTap

    data class Download(val chapterId: Long, val tap: ChapterDownloadTap) : UpdatesRowTap
}

/** Mihon's line « Library last updated » above the updates. */
internal fun LazyListScope.updatesLastUpdatedItem(lastUpdated: Long) {
    item(key = "updates-lastUpdated", contentType = "lastUpdated") {
        UpdatesLastUpdatedHeader(lastUpdated, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
    }
}

@Composable
fun UpdatesLastUpdatedHeader(lastUpdated: Long, modifier: Modifier = Modifier) {
    val now = System.currentTimeMillis()
    val since = when {
        lastUpdated <= 0L -> stringResource(R.string.updates_last_updated_never)
        now - lastUpdated < DateUtils.MINUTE_IN_MILLIS -> stringResource(R.string.ui_date_just_now_label)
        else -> DateUtils.getRelativeTimeSpanString(lastUpdated, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }

    Text(stringResource(R.string.updates_last_updated_message, since), modifier.padding(horizontal =
        MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small), fontStyle = FontStyle.Italic)
}

/** The updates under the header of the day they were found, a tap opening one and a long press selecting it. */
internal fun LazyListScope.updatesUiItems(models: List<UpdatesUiModel>, selectionMode: Boolean, localDay: LocalDay,
    onTap: (UpdatesRowTap) -> Unit) {
    items(models, key = { it.key }, contentType = { if (it is UpdatesUiModel.Header) "header" else "item" }) { model ->
        when (model) {
            is UpdatesUiModel.Header -> ListGroupHeader(relativeDayLabel(Instant.ofEpochMilli(
                model.dateFetch.toEpochMilliseconds()), localDay).resolve(), Modifier.animateItem())
            is UpdatesUiModel.Item -> UpdatesUiItem(model.item, selectionMode, onTap, Modifier.animateItem())
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdatesUiItem(item: UpdatesItem, selectionMode: Boolean, onTap: (UpdatesRowTap) -> Unit,
    modifier: Modifier = Modifier) {
    val update = item.update
    val haptics = rememberNrHaptics()
    val colors = MaterialTheme.colorScheme
    val alpha = if (update.read) ContentAlpha.DISABLED else 1f

    Row(modifier.background(if (item.selected) colors.secondaryContainer else colors.background)
        .combinedClickable(onLongClick = {
            onTap(UpdatesRowTap.Select(update.chapterId, !item.selected, fromLongPress = true))
            haptics.longPress()
        }) {
            onTap(if (selectionMode) UpdatesRowTap.Select(update.chapterId, !item.selected, fromLongPress = false)
                else UpdatesRowTap.Open(update))
        }.height(RowHeight).padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically) {
        NovelCover(update.coverData.fetchable(), null, Modifier.padding(vertical = CoverInset).fillMaxHeight()
            .clip(MaterialTheme.shapes.extraSmall).clickable(enabled = !selectionMode, role = Role.Button,
                onClickLabel = stringResource(R.string.common_open_novel)) {
                onTap(UpdatesRowTap.Cover(update.novelId))
            }, CoverFrame(COVER_RATIO_SQUARE, MaterialTheme.shapes.extraSmall, fallbackTitle = update.novelTitle,
                artworkKey = update.novelId.toString()))

        Column(Modifier.padding(horizontal = MaterialTheme.padding.medium).weight(1f)) {
            Text(update.novelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurface.copy(alpha = alpha))
            UpdateChapterLine(update, alpha)
        }

        ChapterDownloadIndicator(downloadIndication(item.downloadState), enabled = !selectionMode,
            onTap = { onTap(UpdatesRowTap.Download(update.chapterId, it)) })
    }
}

@Composable
private fun UpdateChapterLine(update: UpdatesWithRelations, alpha: Float) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall
    val progress = readProgress(update)

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!update.read) {
            Icon(Icons.Filled.Circle, stringResource(R.string.common_unread_state),
                Modifier.padding(end = MaterialTheme.padding.extraSmall).size(DotSize), tint = colors.primary)
        }

        if (update.bookmark) {
            Icon(Icons.Filled.Bookmark, stringResource(R.string.updates_bookmarked_state),
                Modifier.padding(end = 2.dp).size(BookmarkSize), tint = colors.primary)
        }

        Text(update.chapterName, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = style, color = colors.onSurface.copy(alpha = alpha))

        if (progress != null) {
            Text(stringResource(R.string.updates_progress_label, progress), maxLines = 1, style = style,
                color = colors.onSurface.copy(alpha = ContentAlpha.DISABLED))
        }
    }
}

/** The share of a chapter begun but not read through, from its position among its blocks; null otherwise. */
internal fun readProgress(update: UpdatesWithRelations): Int? {
    val position = update.position
    val blocks = update.blockCount?.takeIf { it > 0 && !update.read && position != ChapterPosition.START }
        ?: return null
    val read = (position.block + position.blockOffset / BLOCK_OFFSET_SCALE) / blocks

    return (read * PERCENT).toInt().coerceIn(1, PERCENT - 1)
}
