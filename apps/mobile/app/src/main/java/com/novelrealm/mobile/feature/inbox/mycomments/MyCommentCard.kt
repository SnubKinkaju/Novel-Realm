package com.novelrealm.mobile.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.http.resolveImageUrl
import com.novelrealm.mobile.ui.date.relativeTimeLabel
import com.novelrealm.mobile.ui.gif.CommentGif
import kotlinx.coroutines.delay

private const val ACTION_ERROR_MILLIS = 3_500L
private const val DELETE_ICON_ALPHA = 0.5f
private const val BODY_MAX_LINES = 4

private val CoverWidth = 32.dp
private val CoverHeight = 44.dp
private val CoverShape = RoundedCornerShape(7.dp)
private val DeleteIconSize = 17.dp

private val NothingWrittenText = EmptyFeedText(
    icon = Icons.AutoMirrored.Outlined.Chat,
    title = "Tu n'as encore rien écrit",
    subtitle = "Tes commentaires de chapitre et de passage se retrouveront tous ici.",
)

internal data class MyCommentsActions(
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpen: (MyCommentDto) -> Unit,
    val onDelete: (MyCommentDto) -> Unit,
    val onActionErrorShown: () -> Unit,
)

internal fun messageCount(total: Long): String = when (total) {
    0L -> ""
    1L -> "1 message"
    else -> "$total messages"
}

/**
 * The "Mes commentaires" tab: everything the user wrote, chapter and passage alike, the most recent first. A card
 * reads the other way round from an alert: the author is known, what is sought is where it was said. Hence the novel
 * first, then the passage quoted, without which an inline comment means nothing, then the message.
 */
@Composable
internal fun InboxMyComments(
    state: MyCommentsUiState,
    actions: MyCommentsActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    // The failure of a deletion clears itself: a banner that stays turns into scenery, and this one has no action.
    val onActionErrorShown by rememberUpdatedState(actions.onActionErrorShown)
    LaunchedEffect(state.actionError) {
        if (state.actionError != null) {
            delay(ACTION_ERROR_MILLIS)
            onActionErrorShown()
        }
    }

    Column(modifier = modifier) {
        InboxToolbar(
            start = {
                Text(
                    text = messageCount(state.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        state.actionError?.let { message -> ActionErrorBanner(message = message) }
        InboxFeed(
            page = FeedPage(
                items = state.comments,
                isLoading = state.isLoading,
                error = state.error,
                isLoadingMore = state.isLoadingMore,
                endReached = state.endReached,
            ),
            spec = FeedSpec(
                key = { it.feedKey },
                dateOf = { it.createdAt },
                empty = NothingWrittenText,
                onRetry = actions.onRetry,
                onLoadMore = actions.onLoadMore,
            ),
            listState = listState,
        ) { comment ->
            MyCommentCard(
                comment = comment,
                onOpen = { actions.onOpen(comment) },
                onDelete = { actions.onDelete(comment) },
            )
        }
    }
}

@Composable
private fun ActionErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun MyCommentCard(comment: MyCommentDto, onOpen: () -> Unit, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }

    InboxCard(onClick = onOpen) {
        CommentPlace(comment = comment, onDelete = { confirmDelete = true })
        CommentPills(comment = comment)

        if (comment.isPassage) {
            Spacer(Modifier.height(10.dp))
            QuoteRail(text = comment.passageExcerpt ?: "Passage introuvable (chapitre modifié)", italic = true)
        }

        CommentMessage(comment = comment)
    }

    if (confirmDelete) {
        DeleteCommentDialog(
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun CommentPlace(comment: MyCommentDto, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NovelThumbnail(coverUrl = comment.novelCoverUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.novelTitle ?: "Roman supprimé",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(3.dp))
            MetaLine(text = metaText("Chap. ${comment.chapterNumber}", relativeTimeLabel(comment.createdAt)))
        }

        // The rare action stays within reach but fades: a rare action that shouts ends up touched by mistake.
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = "Supprimer ce message",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DELETE_ICON_ALPHA),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onDelete)
                .padding(9.dp)
                .size(DeleteIconSize),
        )
    }
}

@Composable
private fun NovelThumbnail(coverUrl: String?) {
    val cover = resolveImageUrl(coverUrl)
    val frame = Modifier
        .size(width = CoverWidth, height = CoverHeight)
        .clip(CoverShape)
    if (cover != null) {
        AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = frame)
    } else {
        Box(modifier = frame.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

@Composable
private fun CommentPills(comment: MyCommentDto) {
    if (!comment.reply && !comment.isPassage) return
    Row(modifier = Modifier.padding(top = 10.dp)) {
        if (comment.reply) {
            TinyPill(label = "Réponse", icon = Icons.AutoMirrored.Filled.Reply)
            Spacer(Modifier.width(6.dp))
        }

        if (comment.isPassage) TinyPill(label = "Passage", icon = Icons.Outlined.FormatQuote)
    }
}

@Composable
private fun CommentMessage(comment: MyCommentDto) {
    val body = comment.body.orEmpty()
    Column {
        if (body.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = BODY_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }

        comment.gifUrl?.let { gif ->
            Spacer(Modifier.height(10.dp))
            CommentGif(gifUrl = gif, previewUrl = comment.gifPreviewUrl)
        }
    }
}

@Composable
private fun DeleteCommentDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Supprimer ce message ?") },
        text = { Text("Il ne sera plus visible par les autres lecteurs. C'est définitif.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
