package com.novelrealm.mobile.core.ui.comment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novelrealm.mobile.core.ui.date.relativeTimeLabel
import com.novelrealm.mobile.core.ui.emoji.EmojiPickerSheet
import com.novelrealm.mobile.core.ui.emoji.ReactionBarInline

private const val PILL_PERCENT = 50
private const val CHIP_ALPHA = 0.07f
private const val MY_CHIP_ALPHA = 0.16f
private const val CHIP_COUNT_ALPHA = 0.7f
private const val ADD_ICON_ALPHA = 0.55f
private const val INACTIVE_ALPHA = 0.4f
private const val EDITED_SUFFIX = " · modifié"

private val EmojiSize = 13.sp
private val VoteUpGreen = Color(0xFF22C55E)
private val VoteDownRed = Color(0xFFEF4444)

/** The two thumbs: each counts its votes and lights up in its own colour when it carries the reader's vote. */
private enum class VoteDirection(
    val value: Int,
    val icon: ImageVector,
    val activeColor: Color,
    val description: String,
) {
    Up(1, Icons.Outlined.ThumbUp, VoteUpGreen, "J'aime"),
    Down(-1, Icons.Outlined.ThumbDown, VoteDownRed, "Je n'aime pas"),
    ;

    fun countOf(comment: ThreadComment): Long = if (this == Up) comment.likeCount else comment.dislikeCount

    fun isMyVote(comment: ThreadComment): Boolean = comment.myVote * value > 0
}

/**
 * The reaction chips under a message, then, once "+" is touched, the quick reaction bar of paragraphs, inline rather
 * than a floating popup: an emoji closes it, its "+" opens the full picker. Touching one of the reader's own chips
 * again removes it, through the same call: the server decides.
 */
@Composable
internal fun CommentReactionArea(
    reactions: List<ThreadReaction>,
    foreground: Color,
    onToggleReaction: ((emoji: String) -> Unit)?,
) {
    var reactionBarOpen by remember { mutableStateOf(false) }
    var emojiPickerOpen by remember { mutableStateOf(false) }

    Column {
        if (reactions.isNotEmpty() || onToggleReaction != null) {
            Spacer(Modifier.height(8.dp))
            ReactionChips(
                reactions = reactions,
                foreground = foreground,
                onToggle = onToggleReaction,
                onAdd = onToggleReaction?.let { { reactionBarOpen = true } },
            )
        }

        if (reactionBarOpen && onToggleReaction != null) {
            Spacer(Modifier.height(6.dp))
            ReactionBarInline(
                onPick = { emoji ->
                    reactionBarOpen = false
                    onToggleReaction(emoji)
                },
                onMore = {
                    reactionBarOpen = false
                    emojiPickerOpen = true
                },
            )
        }

        if (emojiPickerOpen && onToggleReaction != null) {
            Dialog(onDismissRequest = { emojiPickerOpen = false }) {
                EmojiPickerSheet(
                    onPick = { emoji ->
                        emojiPickerOpen = false
                        onToggleReaction(emoji)
                    },
                    onClose = { emojiPickerOpen = false },
                )
            }
        }
    }
}

/** One scrolling line rather than a wrapping one: `FlowRow` is still experimental, which the project avoids. */
@Composable
private fun ReactionChips(
    reactions: List<ThreadReaction>,
    foreground: Color,
    onToggle: ((emoji: String) -> Unit)?,
    onAdd: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        reactions.forEach { reaction ->
            ReactionChip(reaction, foreground, onToggle)
        }

        if (onAdd != null) {
            AddReactionChip(foreground, onAdd)
        }
    }
}

@Composable
private fun ReactionChip(
    reaction: ThreadReaction,
    foreground: Color,
    onToggle: ((emoji: String) -> Unit)?,
) {
    val accent = MaterialTheme.colorScheme.primary
    val toggle = if (onToggle == null) Modifier else Modifier.clickable { onToggle(reaction.emoji) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(PILL_PERCENT))
            .background(if (reaction.mine) accent.copy(alpha = MY_CHIP_ALPHA) else foreground.copy(alpha = CHIP_ALPHA))
            .then(toggle)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(text = reaction.emoji, fontSize = EmojiSize)
        Spacer(Modifier.width(4.dp))
        Text(
            text = reaction.count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (reaction.mine) accent else foreground.copy(alpha = CHIP_COUNT_ALPHA),
        )
    }
}

@Composable
private fun AddReactionChip(foreground: Color, onAdd: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(PILL_PERCENT))
            .background(foreground.copy(alpha = CHIP_ALPHA))
            .clickable(onClick = onAdd)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.AddReaction,
            contentDescription = "Ajouter une réaction",
            tint = foreground.copy(alpha = ADD_ICON_ALPHA),
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * The date on the left, the thumbs on the right. A thumb sets a vote, touching it again removes it, the other one
 * switches it: the server decides and the line shows the vote it returns. Without [onVote] the thumbs only count.
 */
@Composable
internal fun CommentFooter(
    comment: ThreadComment,
    foreground: Color,
    onVote: ((value: Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = relativeTimeLabel(comment.createdAt) + if (comment.edited) EDITED_SUFFIX else "",
            style = MaterialTheme.typography.labelSmall,
            color = foreground.copy(alpha = INACTIVE_ALPHA),
            maxLines = 1,
        )

        Spacer(Modifier.weight(1f))
        VoteThumb(VoteDirection.Up, comment, foreground, onVote)
        Spacer(Modifier.width(14.dp))
        VoteThumb(VoteDirection.Down, comment, foreground, onVote)
    }
}

/** The reader's vote shows by its colour rather than by a filled icon: colour catches the eye more than fill. */
@Composable
private fun VoteThumb(
    direction: VoteDirection,
    comment: ThreadComment,
    foreground: Color,
    onVote: ((value: Int) -> Unit)?,
) {
    val active = direction.isMyVote(comment)
    val count = direction.countOf(comment)
    val tint = if (active) direction.activeColor else foreground.copy(alpha = INACTIVE_ALPHA)
    val vote = if (onVote == null) Modifier else Modifier.clickable { onVote(direction.value) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(PILL_PERCENT))
            .then(vote)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = direction.icon,
            contentDescription = direction.description,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )

        if (count > 0) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = tint,
            )
        }
    }
}
