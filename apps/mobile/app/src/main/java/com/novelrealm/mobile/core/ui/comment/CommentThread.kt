package com.novelrealm.mobile.core.ui.comment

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val RAIL_ALPHA = 0.16f
private const val TOGGLE_LINE_ALPHA = 0.22f
private const val TOGGLE_LABEL_ALPHA = 0.6f
private const val TOGGLE_CHEVRON_ALPHA = 0.5f
private const val CHEVRON_EXPANDED_DEGREES = -90f
private const val CHEVRON_COLLAPSED_DEGREES = 90f
private const val PILL_PERCENT = 50

private val RootAvatarSize = 38.dp
private val ReplyAvatarSize = 30.dp
private val DefaultContentInset = 16.dp
private val RepliesIndent = 32.dp
private val RailOffset = 6.dp
private val RailStroke = 2.dp
private val RailGutter = 20.dp

/**
 * What a thread lets the reader do. Each callback receives the message aimed at and the root of its thread: replying
 * to a reply stays in the same thread on the server, but the person aimed at is the one to mention, then notify.
 */
data class CommentThreadActions(
    val onReply: (target: ThreadComment, root: ThreadComment) -> Unit,
    val onDelete: (comment: ThreadComment, root: ThreadComment) -> Unit,
    val onOpenUser: (Long) -> Unit,
    /** Null where the surface cannot edit, as passage messages: the action then disappears instead of failing. */
    val onEdit: ((comment: ThreadComment, root: ThreadComment) -> Unit)? = null,
    /** Null disables reactions. The same call sets or removes an emoji: the server decides from its state. */
    val onToggleReaction: ((comment: ThreadComment, root: ThreadComment, emoji: String) -> Unit)? = null,
    /** Null hides the thumbs. The value is +1 or -1; the server decides whether it sets, switches or removes it. */
    val onVote: ((comment: ThreadComment, root: ThreadComment, value: Int) -> Unit)? = null,
)

/**
 * How a thread is painted. The thread takes the reader's text colour rather than the Material palette: the reader has
 * its own backgrounds (sepia, OLED) on which Material surfaces would look laid over the page. [contentInset] is the
 * side margin of the content only, so that the press highlight still runs from edge to edge.
 */
data class CommentThreadStyle(
    val foreground: Color = Color.Unspecified,
    val contentInset: Dp = DefaultContentInset,
)

/**
 * A thread, the same on every screen: a root and its replies. The root is set apart by a larger avatar, and the
 * replies, folded by default, hang from one continuous rail that says they all belong to the message above.
 */
@Composable
fun CommentThread(
    root: ThreadComment,
    actions: CommentThreadActions,
    modifier: Modifier = Modifier,
    style: CommentThreadStyle = CommentThreadStyle(),
) {
    val foreground = style.foreground.takeOrElse { MaterialTheme.colorScheme.onSurface }

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        CommentBody(
            comment = root,
            replyTo = null,
            appearance = CommentAppearance(foreground, RootAvatarSize, style.contentInset),
            actions = actions.boundTo(root, root),
        )

        if (root.replies.isNotEmpty()) {
            ThreadReplies(root, actions, foreground, style.contentInset)
        }
    }
}

/** What one message lets the reader do, bound to that message and its root: only its author edits and deletes it. */
internal fun CommentThreadActions.boundTo(comment: ThreadComment, root: ThreadComment) = CommentActions(
    onReply = { onReply(comment, root) },
    onOpenUser = onOpenUser,
    onDelete = { onDelete(comment, root) }.takeIf { comment.mine },
    onEdit = onEdit?.takeIf { comment.mine }?.let { edit -> { edit(comment, root) } },
    onToggleReaction = onToggleReaction?.let { toggle -> { emoji -> toggle(comment, root, emoji) } },
    onVote = onVote?.let { vote -> { value -> vote(comment, root, value) } },
)

/** The replies of a thread: a toggle while folded; once unfolded, the replies, then the toggle below the last one. */
@Composable
private fun ThreadReplies(
    root: ThreadComment,
    actions: CommentThreadActions,
    foreground: Color,
    contentInset: Dp,
) {
    var expanded by remember(root.id) { mutableStateOf(false) }
    val groupInset = contentInset + RepliesIndent

    Column {
        Spacer(Modifier.height(if (expanded) 14.dp else 10.dp))

        if (expanded) {
            ReplyGroup(
                root = root,
                actions = actions,
                foreground = foreground,
                modifier = Modifier.padding(start = groupInset, end = contentInset),
            )

            Spacer(Modifier.height(12.dp))
        }

        Box(modifier = Modifier.padding(start = groupInset)) {
            RepliesToggle(
                count = root.replies.size,
                expanded = expanded,
                foreground = foreground,
                onToggle = { expanded = !expanded },
            )
        }
    }
}

/**
 * The unfolded replies, along their rail. The rail is painted behind the column rather than laid out as a child that
 * fills its height: the minimum intrinsic height of a reply holding a GIF (an aspect ratio, whose intrinsic size is
 * about 0) is underestimated, and the GIF would overflow the date and thumbs line below it.
 */
@Composable
private fun ReplyGroup(
    root: ThreadComment,
    actions: CommentThreadActions,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    val railColor = foreground.copy(alpha = RAIL_ALPHA)
    val railStroke = with(LocalDensity.current) { RailStroke.toPx() }
    val railX = with(LocalDensity.current) { RailOffset.toPx() }

    Column(
        modifier = modifier
            .drawBehind {
                drawLine(
                    color = railColor,
                    start = Offset(railX, 0f),
                    end = Offset(railX, size.height),
                    strokeWidth = railStroke,
                    cap = StrokeCap.Round,
                )
            }
            .padding(start = RailGutter),
    ) {
        root.replies.forEachIndexed { index, reply ->
            if (index > 0) Spacer(Modifier.height(16.dp))
            CommentBody(
                comment = reply,
                replyTo = replyTargetOf(reply, root),
                appearance = CommentAppearance(foreground, ReplyAvatarSize, contentInset = 0.dp),
                actions = actions.boundTo(reply, root),
            )
        }
    }
}

/** "Afficher N réponses" or "Masquer les réponses", led by a short line that hooks it to the rail. */
@Composable
private fun RepliesToggle(
    count: Int,
    expanded: Boolean,
    foreground: Color,
    onToggle: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 5.dp, horizontal = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(1.dp)
                .clip(RoundedCornerShape(PILL_PERCENT))
                .background(foreground.copy(alpha = TOGGLE_LINE_ALPHA)),
        )

        Spacer(Modifier.width(12.dp))
        Text(
            text = repliesToggleLabel(count, expanded),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = foreground.copy(alpha = TOGGLE_LABEL_ALPHA),
        )

        Spacer(Modifier.width(3.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = foreground.copy(alpha = TOGGLE_CHEVRON_ALPHA),
            modifier = Modifier
                .size(17.dp)
                .rotate(if (expanded) CHEVRON_EXPANDED_DEGREES else CHEVRON_COLLAPSED_DEGREES),
        )
    }
}

internal fun repliesToggleLabel(count: Int, expanded: Boolean): String = when {
    expanded -> "Masquer les réponses"
    count > 1 -> "Afficher $count réponses"
    else -> "Afficher $count réponse"
}
