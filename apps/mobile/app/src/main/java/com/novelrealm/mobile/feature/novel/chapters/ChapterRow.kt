package com.novelrealm.mobile.ui.detail.chapters

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.catalog.displayTitle
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto

private const val BOOKMARKED_LABEL = "Chapitre en signet"

private const val SELECTED_BACKGROUND_ALPHA = 0.14f
private const val READ_TITLE_ALPHA = 0.45f
private const val READ_NUMBER_ALPHA = 0.5f
private const val COMMENT_COUNT_ALPHA = 0.75f

/** A position strictly between the start and the end of a chapter: the reader began it and left before its end. */
private val StartedPositions = 1..99

private val UnreadDotSize = 8.dp
private val UnreadDotGap = 12.dp

data class ChapterRowState(
    val chapter: ChapterDto,
    val progress: ChapterProgressDto?,
    val bookmarked: Boolean,
    val commentCount: Long,
    val selected: Boolean,
) {
    val read: Boolean get() = progress?.read == true

    val startedPercent: Int?
        get() = progress?.scrollPosition?.takeIf { !read && it in StartedPositions }
}

data class ChapterRowActions(
    val onClick: (chapterId: Long) -> Unit,
    val onLongClick: (chapterId: Long) -> Unit,
    val onToggleRead: (chapterId: Long, read: Boolean) -> Unit,
    val onToggleBookmark: (chapterId: Long) -> Unit,
    val onMarkUpToHere: (chapterId: Long) -> Unit,
)

/** The long press goes through `detectTapGestures`, `combinedClickable` being still experimental. */
@Composable
fun ChapterRow(row: ChapterRowState, actions: ChapterRowActions, modifier: Modifier = Modifier) {
    val chapterId = row.chapter.id
    val currentActions by rememberUpdatedState(actions)
    val background = if (row.selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_BACKGROUND_ALPHA)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .pointerInput(chapterId) {
                detectTapGestures(
                    onTap = { currentActions.onClick(chapterId) },
                    onLongPress = { currentActions.onLongClick(chapterId) },
                )
            }
            .padding(start = 20.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UnreadMarker(read = row.read)
        Column(modifier = Modifier.weight(1f)) {
            ChapterTitleLine(row = row)
            Spacer(Modifier.height(2.dp))
            ChapterDetailsLine(row = row)
        }

        // Compose serves the pointer to the children first: a tap on the menu does not toggle the row as well.
        ChapterRowMenu(row = row, actions = actions)
    }
}

@Composable
private fun UnreadMarker(read: Boolean) {
    if (read) {
        Spacer(Modifier.width(UnreadDotSize + UnreadDotGap))
    } else {
        Box(
            modifier = Modifier
                .padding(end = UnreadDotGap)
                .size(UnreadDotSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun ChapterTitleLine(row: ChapterRowState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (row.bookmarked) {
            Icon(
                Icons.Filled.Bookmark,
                contentDescription = BOOKMARKED_LABEL,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.width(4.dp))
        }

        Text(
            text = row.chapter.displayTitle,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (row.read) FontWeight.Normal else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (row.read) READ_TITLE_ALPHA else 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChapterDetailsLine(row: ChapterRowState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Chapitre ${row.chapter.chapterNumber}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (row.read) READ_NUMBER_ALPHA else 1f),
        )

        row.startedPercent?.let { percent ->
            Text(
                text = " · commencé ($percent %)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        // A chapter nobody commented on shows nothing: a "0" on every row would say nothing.
        if (row.commentCount > 0) CommentCount(count = row.commentCount)
    }
}

@Composable
private fun CommentCount(count: Long) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = COMMENT_COUNT_ALPHA)

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
        Icon(
            Icons.AutoMirrored.Outlined.Comment,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = tint,
        )

        Spacer(Modifier.width(3.dp))
        Text(text = "$count", style = MaterialTheme.typography.bodySmall, color = tint)
    }
}
