package com.novelrealm.mobile.ui.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novelrealm.mobile.data.remote.http.resolveImageUrl

private const val AUTHOR_ALPHA = 0.62f
private const val REPLY_ARROW_ALPHA = 0.4f
private const val AVATAR_PLACEHOLDER_ALPHA = 0.1f
private const val AVATAR_INITIAL_ALPHA = 0.7f
private const val ANONYMOUS_PSEUDO = "Lecteur"
private const val UNKNOWN_INITIAL = "?"

/**
 * The pseudo of the author, followed by the person aimed at when a reply addresses someone other than the root. The
 * author is greyed, the message being what counts; the reader's own pseudo keeps the accent.
 */
@Composable
internal fun CommentAuthorLine(
    comment: ThreadComment,
    replyTo: String?,
    foreground: Color,
    onOpenUser: (Long) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = comment.pseudo.orEmpty().ifBlank { ANONYMOUS_PSEUDO },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (comment.mine) MaterialTheme.colorScheme.primary else foreground.copy(alpha = AUTHOR_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .opensProfile(comment.userId, RoundedCornerShape(4.dp), onOpenUser),
        )

        if (replyTo != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = foreground.copy(alpha = REPLY_ARROW_ALPHA),
                modifier = Modifier.size(16.dp),
            )

            Text(
                text = replyTo,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = foreground.copy(alpha = AUTHOR_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** The avatar of the author, or the initial of the pseudo when there is none; it opens the author's profile. */
@Composable
internal fun CommentAvatar(
    comment: ThreadComment,
    appearance: CommentAppearance,
    onOpenUser: (Long) -> Unit,
) {
    val avatarModifier = Modifier
        .size(appearance.avatarSize)
        .clip(CircleShape)
    val imageUrl = resolveImageUrl(comment.avatarUrl)

    if (imageUrl != null) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = avatarModifier.opensProfile(comment.userId, CircleShape, onOpenUser),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = avatarModifier
                .background(appearance.foreground.copy(alpha = AVATAR_PLACEHOLDER_ALPHA))
                .opensProfile(comment.userId, CircleShape, onOpenUser),
        ) {
            Text(
                text = comment.pseudo.orEmpty().take(1).uppercase().ifBlank { UNKNOWN_INITIAL },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = appearance.foreground.copy(alpha = AVATAR_INITIAL_ALPHA),
            )
        }
    }
}

private fun Modifier.opensProfile(userId: Long?, shape: Shape, onOpenUser: (Long) -> Unit): Modifier =
    if (userId == null) this else clip(shape).clickable { onOpenUser(userId) }
