package com.novelrealm.mobile.feature.reader.comment.discussion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.mobile.core.ui.comment.CommentThread
import com.novelrealm.mobile.core.ui.comment.CommentThreadActions
import com.novelrealm.mobile.core.ui.comment.CommentThreadStyle
import com.novelrealm.mobile.core.ui.comment.ThreadComment
import com.novelrealm.mobile.core.ui.comment.toThreadComment

private const val PILL_PERCENT = 50
private const val PROGRESS_ALPHA = 0.4f
private const val ERROR_ALPHA = 0.6f
private const val EMPTY_ALPHA = 0.5f
private const val TOTAL_ALPHA = 0.45f
private const val WRITE_BORDER_ALPHA = 0.45f

private val HeadingLetterSpacing = 2.sp

/**
 * The chapter discussion, laid in the flow of the chapter: reading on past its end leads to it. It is painted with
 * the reader's text colour [foreground] rather than the Material palette, which would look pasted over a sepia or
 * OLED page.
 *
 * Writing happens in the composer sheet, not here: the chapter body sits inside the horizontal drag that changes
 * chapter, and a text field there would fight it for every gesture, while the keyboard would push the chapter.
 */
@Composable
internal fun ChapterCommentsPanel(
    chapterId: Long,
    foreground: Color,
    onOpenUser: (Long) -> Unit,
    viewModel: ChapterCommentsViewModel = viewModel(
        key = commentsKey(chapterId),
        factory = ChapterCommentsViewModel.factory(chapterId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ChapterCommentsContent(
        uiState = uiState,
        foreground = foreground,
        onAction = { action ->
            if (action is ChapterCommentsAction.OpenUser) onOpenUser(action.userId) else viewModel.onAction(action)
        },
    )
}

/** The key of the discussion of a chapter: its section in the page and its composer share one ViewModel. */
internal fun commentsKey(chapterId: Long): String = "comments-$chapterId"

@Composable
internal fun ChapterCommentsContent(
    uiState: ChapterCommentsUiState,
    foreground: Color,
    onAction: (ChapterCommentsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = uiState.error

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeading(total = uiState.total, foreground = foreground)
        Spacer(Modifier.height(16.dp))
        WriteButton(onClick = { onAction(ChapterCommentsAction.StartNewThread) })

        when {
            uiState.isLoading -> DiscussionProgress(foreground, size = 22.dp, modifier = Modifier.padding(top = 20.dp))
            error != null -> DiscussionError(error, foreground, onRetry = { onAction(ChapterCommentsAction.Retry) })
            uiState.threads.isEmpty() -> Text(
                text = "Personne n'a encore réagi à ce chapitre.",
                style = MaterialTheme.typography.bodyMedium,
                color = foreground.copy(alpha = EMPTY_ALPHA),
                modifier = Modifier.padding(top = 18.dp),
            )

            else -> DiscussionThreads(uiState, foreground, onAction)
        }

        uiState.actionError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** Modelled on the heading of the chapter, so that the discussion reads as a new part of the page. */
@Composable
private fun SectionHeading(total: Long, foreground: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "COMMENTAIRES",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = HeadingLetterSpacing,
                color = MaterialTheme.colorScheme.primary,
            )

            if (total > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$total",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = foreground.copy(alpha = TOTAL_ALPHA),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(PILL_PERCENT))
                .background(
                    Brush.horizontalGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0f)),
                    ),
                ),
        )
    }
}

/**
 * Outlined, while "next chapter" just above is filled: two filled buttons side by side would compete for attention,
 * and the expected action at the end of a chapter remains to read on.
 */
@Composable
private fun WriteButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)

    Surface(color = Color.Transparent, shape = shape, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = WRITE_BORDER_ALPHA), shape)
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.Comment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )

            Spacer(Modifier.width(8.dp))
            Text(
                text = "Écrire un commentaire",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DiscussionError(message: String, foreground: Color, onRetry: () -> Unit) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = foreground.copy(alpha = ERROR_ALPHA),
        )

        Spacer(Modifier.height(6.dp))
        TextAction(label = "Réessayer", onClick = onRetry)
    }
}

@Composable
private fun DiscussionThreads(
    state: ChapterCommentsUiState,
    foreground: Color,
    onAction: (ChapterCommentsAction) -> Unit,
) {
    Column {
        state.threads.forEach { thread ->
            ChapterThread(thread, foreground, onAction)
        }

        if (!state.endReached) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                if (state.isLoadingMore) {
                    DiscussionProgress(foreground, size = 20.dp)
                } else {
                    TextAction(
                        label = "Voir plus de commentaires",
                        onClick = { onAction(ChapterCommentsAction.LoadMore) },
                    )
                }
            }
        }
    }
}

/**
 * One thread, drawn by the thread shared with passages. The table from id to DTO hands the ViewModel back the object
 * it expects, without passing it through the display. The reader already sets the side margin around this section,
 * so the thread adds none, which keeps its press highlight running to the edges of the text column.
 */
@Composable
private fun ChapterThread(
    thread: ChapterCommentResponse,
    foreground: Color,
    onAction: (ChapterCommentsAction) -> Unit,
) {
    val commentsById = remember(thread) { (listOf(thread) + thread.replies).associateBy { it.id } }
    val root = remember(thread) { thread.toThreadComment() }

    CommentThread(
        root = root,
        actions = threadActions(commentsById, onAction),
        modifier = Modifier.padding(top = 16.dp),
        style = CommentThreadStyle(foreground = foreground, contentInset = 0.dp),
    )
}

private fun threadActions(
    commentsById: Map<Long, ChapterCommentResponse>,
    onAction: (ChapterCommentsAction) -> Unit,
): CommentThreadActions {
    // The root a reply hangs from, or null for the root itself.
    val rootOfReply = { comment: ThreadComment, root: ThreadComment -> root.id.takeIf { comment.id != root.id } }

    return CommentThreadActions(
        onReply = { target, root ->
            val mention = target.id != root.id
            onAction(ChapterCommentsAction.StartReply(root.id, target.userId, target.pseudo, mention))
        },
        onDelete = { comment, root ->
            commentsById[comment.id]?.let { onAction(ChapterCommentsAction.Delete(it, rootOfReply(comment, root))) }
        },
        onOpenUser = { userId -> onAction(ChapterCommentsAction.OpenUser(userId)) },
        onEdit = { comment, root ->
            commentsById[comment.id]?.let { onAction(ChapterCommentsAction.StartEdit(it, rootOfReply(comment, root))) }
        },
        onToggleReaction = { comment, _, emoji -> onAction(ChapterCommentsAction.React(comment.id, emoji)) },
        onVote = { comment, _, value -> onAction(ChapterCommentsAction.Vote(comment.id, value)) },
    )
}

@Composable
private fun DiscussionProgress(foreground: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxWidth()) {
        CircularProgressIndicator(
            modifier = Modifier.size(size),
            strokeWidth = 2.dp,
            color = foreground.copy(alpha = PROGRESS_ALPHA),
        )
    }
}

@Composable
private fun TextAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
    )
}
