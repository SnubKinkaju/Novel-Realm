package com.novelrealm.mobile.core.ui.comment

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.core.ui.gif.CommentGif
import com.novelrealm.mobile.core.ui.mention.MentionText
import com.novelrealm.mobile.core.ui.mention.MentionedText

private const val PRESSED_SCALE = 0.98f
private const val PRESSED_HIGHLIGHT_ALPHA = 0.06f
private const val PRESS_HIGHLIGHT_MILLIS = 120
private const val TOMBSTONE_AVATAR_ALPHA = 0.07f
private const val TOMBSTONE_TEXT_ALPHA = 0.4f
private const val BODY_TEXT_ALPHA = 0.95f
private const val VEIL_BACKGROUND_ALPHA = 0.07f
private const val VEIL_CONTENT_ALPHA = 0.6f

private val BodyLineHeight = 20.sp

/** How one message is painted inside its thread. */
internal data class CommentAppearance(
    val foreground: Color,
    val avatarSize: Dp,
    val contentInset: Dp,
)

/** What one message lets the reader do, bound to that message; a null action is not offered. */
internal data class CommentActions(
    val onReply: () -> Unit,
    val onOpenUser: (Long) -> Unit,
    val onDelete: (() -> Unit)?,
    val onEdit: (() -> Unit)?,
    val onToggleReaction: ((emoji: String) -> Unit)?,
    val onVote: ((value: Int) -> Unit)?,
)

/** A tap and a long press on a message: the tap replies, the long press opens the action menu. */
private data class MessageGestures(
    val onTap: () -> Unit,
    val onLongPress: () -> Unit,
)

/** One message of a thread, or the tombstone of a deleted one whose replies still live. */
@Composable
internal fun CommentBody(
    comment: ThreadComment,
    replyTo: String?,
    appearance: CommentAppearance,
    actions: CommentActions,
) {
    if (comment.deleted) {
        DeletedComment(appearance)
    } else {
        key(comment.id) {
            LiveComment(comment, replyTo, appearance, actions)
        }
    }
}

@Composable
private fun DeletedComment(appearance: CommentAppearance) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(appearance.avatarSize)
                .clip(CircleShape)
                .background(appearance.foreground.copy(alpha = TOMBSTONE_AVATAR_ALPHA)),
        )

        Spacer(Modifier.width(10.dp))
        Text(
            text = "Message supprimé",
            style = MaterialTheme.typography.bodySmall,
            color = appearance.foreground.copy(alpha = TOMBSTONE_TEXT_ALPHA),
        )
    }
}

/**
 * A message that still stands. A spoiler is hidden behind a veil rather than blurred: `Modifier.blur` does nothing
 * before Android 12, and a blur that does not apply reveals what it should hide. Until revealed, the message takes no
 * gesture: acting on a spoiler the reader did not agree to see would make no sense.
 */
@Composable
private fun LiveComment(
    comment: ThreadComment,
    replyTo: String?,
    appearance: CommentAppearance,
    actions: CommentActions,
) {
    var revealed by remember { mutableStateOf(!comment.spoiler) }
    var openDialog by remember { mutableStateOf<CommentDialogKind?>(null) }
    val gestures = MessageGestures(
        onTap = actions.onReply,
        onLongPress = { openDialog = CommentDialogKind.ActionMenu },
    ).takeIf { revealed }

    PressableRow(appearance, gestures) {
        CommentAvatar(comment, appearance, actions.onOpenUser)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            CommentAuthorLine(comment, replyTo, appearance.foreground, actions.onOpenUser)

            if (revealed) {
                CommentContent(comment, appearance.foreground, actions.onOpenUser)
                CommentReactionArea(comment.reactions, appearance.foreground, actions.onToggleReaction)
            } else {
                SpoilerVeil(
                    foreground = appearance.foreground,
                    onReveal = { revealed = true },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            CommentFooter(
                comment = comment,
                foreground = appearance.foreground,
                onVote = actions.onVote,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }

    CommentDialog(
        dialog = openDialog,
        actions = actions,
        onDialogChange = { openDialog = it },
    )
}

/**
 * The row of a message, which sinks slightly and tints while a finger rests on it, tap and long press alike. The
 * highlight runs from edge to edge; only the content keeps the side inset.
 */
@Composable
private fun PressableRow(
    appearance: CommentAppearance,
    gestures: MessageGestures?,
    content: @Composable RowScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "commentPressScale",
    )

    val highlightAlpha by animateFloatAsState(
        targetValue = if (pressed) PRESSED_HIGHLIGHT_ALPHA else 0f,
        animationSpec = tween(durationMillis = PRESS_HIGHLIGHT_MILLIS),
        label = "commentPressBg",
    )

    val currentGestures by rememberUpdatedState(gestures)
    val gestureModifier = if (gestures == null) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { currentGestures?.onTap?.invoke() },
                onLongPress = { currentGestures?.onLongPress?.invoke() },
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(appearance.foreground.copy(alpha = highlightAlpha))
            .then(gestureModifier)
            .padding(horizontal = appearance.contentInset, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun CommentContent(comment: ThreadComment, foreground: Color, onOpenUser: (Long) -> Unit) {
    Column {
        if (comment.body.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            MentionText(
                text = MentionedText(comment.body, comment.mentions),
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = foreground.copy(alpha = BODY_TEXT_ALPHA),
                    lineHeight = BodyLineHeight,
                ),
                onMentionClick = onOpenUser,
            )
        }

        comment.gifUrl?.let { gif ->
            Spacer(Modifier.height(7.dp))
            CommentGif(gifUrl = gif, previewUrl = comment.gifPreviewUrl)
        }
    }
}

@Composable
private fun SpoilerVeil(foreground: Color, onReveal: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(foreground.copy(alpha = VEIL_BACKGROUND_ALPHA))
            .clickable(onClick = onReveal)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Visibility,
            contentDescription = null,
            tint = foreground.copy(alpha = VEIL_CONTENT_ALPHA),
            modifier = Modifier.size(14.dp),
        )

        Spacer(Modifier.width(8.dp))
        Text(
            text = "Spoiler — toucher pour révéler",
            style = MaterialTheme.typography.labelSmall,
            color = foreground.copy(alpha = VEIL_CONTENT_ALPHA),
        )
    }
}
