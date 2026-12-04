package com.novelrealm.mobile.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.ui.date.relativeDayLabel
import com.novelrealm.mobile.ui.date.timeLabel
import com.novelrealm.mobile.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.ui.novel.CoverFrame
import com.novelrealm.mobile.ui.novel.NovelCover
import com.novelrealm.mobile.ui.paging.LoadMoreNearEnd

private const val TITLE_LINES = 2
private const val DETAILS_SEPARATOR = " • "

private val PARTLY_READ = 1..99

data class HistoryActions(
    val onOpenReader: (novelId: Long, chapterId: Long) -> Unit,
    val onDelete: (HistoryEntryDto) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
)

internal fun historyDetails(entry: HistoryEntryDto): String = buildList {
    add("Chapitre ${entry.chapterNumber}")

    val time = timeLabel(entry.readAt)

    if (time.isNotBlank()) add(time)

    if (!entry.read && entry.scrollPosition in PARTLY_READ) add("${entry.scrollPosition} %")
}.joinToString(DETAILS_SEPARATOR)

@Composable
internal fun HistoryList(
    entries: List<HistoryEntryDto>,
    isLoadingMore: Boolean,
    actions: HistoryActions,
) {
    val listState = rememberLazyListState()
    LoadMoreNearEnd(listState = listState, onLoadMore = actions.onLoadMore)

    val entriesByDay = entries.groupBy { relativeDayLabel(it.readAt) }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        entriesByDay.forEach { (dayLabel, dayEntries) ->
            item { DayHeader(dayLabel) }
            dayEntries.forEach { entry ->
                item {
                    HistoryRow(
                        entry = entry,
                        onClick = { actions.onOpenReader(entry.novelId, entry.chapterId) },
                        onDelete = { actions.onDelete(entry) },
                    )
                }
            }
        }

        if (isLoadingMore) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) { CircularProgressIndicator() }
            }
        }
    }
}

@Composable
private fun DayHeader(dayLabel: String) {
    Text(
        text = dayLabel,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun HistoryRow(
    entry: HistoryEntryDto,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        NovelCover(
            coverUrl = entry.novelCoverImageUrl,
            contentDescription = entry.novelTitle,
            frame = CoverFrame(ratio = COVER_RATIO_SQUARE),
            modifier = Modifier.width(52.dp),
        )

        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.novelTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = historyDetails(entry),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onDelete) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "Retirer de l'historique",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
