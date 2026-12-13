package com.novelrealm.mobile.core.ui.comment.message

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.gesture.compactTouchTarget
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.comment.thread.ThreadComment
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.core.ui.date.rememberDateFormatter

private const val AUTHOR_ALPHA = 0.92f
private const val META_ALPHA = 0.64f
private const val REPLY_ARROW_ALPHA = 0.35f
private const val META_SEPARATOR = " · "

@Composable
internal fun CommentHeaderLine(
    comment: ThreadComment,
    replyTo: String?,
    foreground: Color,
    onOpenUser: (Long) -> Unit,
) {
    val meta = foreground.copy(alpha = META_ALPHA)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = comment.pseudo.orEmpty().ifBlank { stringResource(R.string.ui_comment_reader_label) },
            style = MaterialTheme.typography.labelLarge,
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
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        Text(
            text = META_SEPARATOR + relativeTimeLabel(comment.createdAt,
                formatter = rememberDateFormatter()).resolve() +

                if (comment.edited) META_SEPARATOR + stringResource(R.string.ui_comment_edited_label) else "",
            style = MaterialTheme.typography.labelMedium,
            color = meta,
            maxLines = 1,
        )
    }
}

@Composable
internal fun NrAppearance.CommentAvatar(
    comment: ThreadComment,
    appearance: CommentAppearance,
    onOpenUser: (Long) -> Unit,
) {
    val label = comment.pseudo?.let {
        stringResource(R.string.ui_comment_member_profile_description, it)
    } ?: stringResource(R.string.ui_comment_profile_description)

    Box(Modifier.compactTouchTarget(appearance.avatarSize, appearance.avatarSize)
        .opensProfile(comment.userId, CircleShape, onOpenUser).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) {
        UserAvatar(AvatarIdentity(comment.userId, comment.pseudo, comment.avatarUrl), appearance.avatarSize, owner =
            this@CommentAvatar)
    }
}

private fun Modifier.opensProfile(userId: Long?, shape: Shape, onOpenUser: (Long) -> Unit): Modifier =
    if (userId == null) this else clip(shape).clickable { onOpenUser(userId) }
