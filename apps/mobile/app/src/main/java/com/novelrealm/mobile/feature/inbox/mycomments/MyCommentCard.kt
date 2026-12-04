package com.novelrealm.mobile.feature.inbox.mycomments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.client.model.MyCommentResponse
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.core.ui.gif.CommentGif
import com.novelrealm.mobile.feature.inbox.feed.InboxCard
import com.novelrealm.mobile.feature.inbox.feed.MetaLine
import com.novelrealm.mobile.feature.inbox.feed.QuoteRail
import com.novelrealm.mobile.feature.inbox.feed.TinyPill
import com.novelrealm.mobile.feature.inbox.feed.metaText

private const val DELETE_ICON_ALPHA = 0.5f
private const val BODY_MAX_LINES = 4

private val CoverWidth = 32.dp
private val CoverHeight = 44.dp
private val CoverShape = RoundedCornerShape(7.dp)
private val DeleteIconSize = 17.dp

@Composable
internal fun MyCommentCard(comment: MyCommentResponse, onOpen: () -> Unit, onDelete: () -> Unit) {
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
private fun CommentPlace(comment: MyCommentResponse, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NovelThumbnail(coverUrl = comment.novelCoverUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.novelTitle,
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
private fun CommentPills(comment: MyCommentResponse) {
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
private fun CommentMessage(comment: MyCommentResponse) {
    val body = comment.body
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
