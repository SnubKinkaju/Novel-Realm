package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.PassageCommentResponse
import com.novelrealm.mobile.core.ui.comment.CommentThread
import com.novelrealm.mobile.core.ui.comment.CommentThreadActions
import com.novelrealm.mobile.core.ui.comment.toThreadComment
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialAction

private const val EMPTY_THREAD_TEXT = "Personne n'a encore réagi à ce passage."
private const val ERROR_MAX_LINES = 3

/**
 * The comments of the passage, scrolling between the header and the composer. The list has no side padding, so that
 * the press highlight of a comment spans the sheet: [CommentThread] insets its own content, the other states their own.
 */
@Composable
internal fun ThreadCommentList(
    loading: Boolean,
    thread: List<PassageCommentResponse>,
    onAction: (PassageSocialAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        when {
            loading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }

            thread.isEmpty() -> Text(
                text = EMPTY_THREAD_TEXT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )

            else -> thread.forEach { root -> PassageCommentThread(root = root, onAction = onAction) }
        }
    }
}

/**
 * A root and its replies, drawn by the component of the end-of-chapter discussion so that a reply reads the same
 * everywhere. The table by id hands the screen back the comment it expects, without passing it through the display.
 */
@Composable
private fun PassageCommentThread(root: PassageCommentResponse, onAction: (PassageSocialAction) -> Unit) {
    val commentsById = remember(root) { (listOf(root) + root.replies).associateBy { comment -> comment.id } }

    CommentThread(
        root = remember(root) { root.toThreadComment() },
        actions = CommentThreadActions(
            onReply = { target, _ -> commentsById[target.id]?.let { onAction(PassageSocialAction.StartReply(it)) } },
            onDelete = { comment, _ -> commentsById[comment.id]?.let { onAction(PassageSocialAction.Delete(it)) } },
            onOpenUser = { userId -> onAction(PassageSocialAction.OpenUser(userId)) },
            onToggleReaction = { comment, _, emoji -> onAction(PassageSocialAction.ReactToComment(comment.id, emoji)) },
            onVote = { comment, _, value -> onAction(PassageSocialAction.VoteComment(comment.id, value)) },
        ),
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

/** A bounded error, so that a message never takes more room than the discussion it interrupts. */
@Composable
internal fun ThreadErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            maxLines = ERROR_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
