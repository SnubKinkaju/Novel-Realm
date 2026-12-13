package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.R

internal fun LazyListScope.chapterListSection(content: ChapterListContent, onAction: (NovelDetailAction) -> Unit) {
    if (content.chapters.isNotEmpty()) {
        items(content.chapters, key = { it.id }, contentType = { "chapter" }) { chapter ->
            val label = remember(chapter.createdAt, content.day) {
                relativeDayLabel(chapter.createdAt, content.day)
            }.resolve()

            ChapterRow(content.rowOf(chapter, label), onAction)
        }
    } else {
        item(key = "chapter-state") { ChapterListMessage(content.summary, onAction) }
    }
}

/**
 * The chapters of the list, and how one becomes a row once it is on screen: its selection, its marks and its download
 * are read for the visible rows only, so a tap or a download tick builds no list of every chapter.
 */
internal class ChapterListContent(val chapters: List<ChapterResponse>, val summary: ChapterListSummary,
    val day: LocalDay, val rowOf: (ChapterResponse, String) -> ChapterRowUiState)

@Composable
private fun ChapterListMessage(summary: ChapterListSummary, onAction: (NovelDetailAction) -> Unit) {
    val failed = summary.failed && summary.total == 0
    val message = when {
        failed -> stringResource(R.string.novel_chapters_unavailable_empty)
        summary.total == 0 -> stringResource(R.string.novel_chapters_empty)
        else -> stringResource(R.string.novel_chapters_no_matches_empty)
    }

    val label = stringResource(if (failed) R.string.common_retry else R.string.novel_reset_filters_label)
    val action = if (failed) NovelDetailAction.Refresh else NovelDetailAction.ClearFilters

    EmptyScreen(message, Modifier.fillMaxWidth().height(240.dp),
        actionLabel = label.takeIf { failed || summary.filtered },
        onAction = { onAction(action) })
}
