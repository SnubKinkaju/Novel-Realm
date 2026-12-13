// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.history.overview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.designsystem.row.ListGroupHeader
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.date.calendarDay
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.date.rememberDatePatterns
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.core.ui.date.timeLabel
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun HistoryList(
    rows: List<HistoryEntryResponse>,
    ui: HistoryUiState,
    list: LazyListState,
    onAction: (HistoryAction) -> Unit,
) {
    val localDay = rememberLocalDay()
    val days = remember(rows, localDay.date, localDay.zone) { rows.groupBy { calendarDay(it.readAt, localDay.zone) } }

    // Keyed on what can change the answer, so a page that adds no row asks for no other on its own.
    LoadMoreEffect(list, rows.size to ui.endReached) { if (ui.canPrefetch) onAction(HistoryAction.LoadMore) }

    VerticalFastScroller(list, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            days.forEach { (day, entries) ->
                item(key = "day.$day", contentType = "day") {
                    ListGroupHeader(relativeDayLabel(entries.first().readAt, localDay).resolve())
                }

                items(entries, key = { it.chapterId }, contentType = { "chapter" }) { entry ->
                    HistoryRow(entry, localDay.zone, ui, onAction)
                }
            }

            if (ui.isLoadingMore) item(key = "more", contentType = "more") { NrLoadingFooter() }

            ui.pageError?.let { message ->
                item(key = "more-error", contentType = "more") {
                    NrPageError(message.resolve(), { onAction(HistoryAction.LoadMore) })
                }
            }
        }
    }
}

internal fun historySubtitle(entry: HistoryEntryResponse, zone: ZoneId, time: DateTimeFormatter): UiText =
    UiText.Resource(R.string.history_chapter_time_subtitle,
        listOf(UiText.Resource(R.string.common_chapter_number_short, listOf(entry.chapterNumber)),
            timeLabel(entry.readAt, zone, time)))

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(entry: HistoryEntryResponse, zone: ZoneId, ui: HistoryUiState, action: (HistoryAction) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val textColor = if (entry.read) MaterialTheme.colorScheme.onSurfaceVariant else ink
    val coverDescription = stringResource(R.string.history_cover_description, entry.novelTitle)
    val readDescription = stringResource(R.string.history_read_state)
    Row(Modifier.fillMaxWidth().combinedClickable(onClickLabel = stringResource(R.string.history_resume_description),
        onLongClickLabel = stringResource(R.string.history_clear_novel_description),
        onLongClick = { action(HistoryAction.AskClearEntry(entry.chapterId)) }) {
        action(HistoryAction.OpenReader(entry.novelId, entry.chapterId))
    }.heightIn(min = 96.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.height(80.dp).aspectRatio(COVER_RATIO_BOOK).clip(MaterialTheme.shapes.extraSmall)
            .semantics { contentDescription = coverDescription }
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.common_open_novel)) {
                action(HistoryAction.OpenNovel(entry.novelId))
            }) {
            val frame = CoverFrame(COVER_RATIO_BOOK, MaterialTheme.shapes.extraSmall,
                artworkKey = entry.novelId.toString())
            NovelCover(entry.novelCoverImageUrl, null, Modifier.fillMaxSize(), frame)
        }

        Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp).semantics {
            if (entry.read) stateDescription = readDescription
        }) {
            Text(entry.novelTitle, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium)
            Text(historySubtitle(entry, zone, rememberDatePatterns().time).resolve(), Modifier.padding(top = 4.dp),
                color = textColor,
                style = MaterialTheme.typography.bodyMedium)
        }

        if (ui.libraryIds?.contains(entry.novelId) == false) {
            IconButton(onClick = { action(HistoryAction.AddToLibrary(entry.novelId)) },
                enabled = !ui.isOffline && entry.novelId !in ui.adding) {
                Icon(Icons.Rounded.Favorite, stringResource(R.string.history_add_to_library_description))
            }
        }

        IconButton(onClick = { action(HistoryAction.Hide(entry.chapterId, entry.readAt)) }, enabled = !ui.deleting) {
            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.common_delete))
        }
    }
}
