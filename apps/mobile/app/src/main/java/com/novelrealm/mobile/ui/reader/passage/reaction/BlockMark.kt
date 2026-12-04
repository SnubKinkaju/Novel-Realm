package com.novelrealm.mobile.ui.reader.passage.reaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto

private const val MARK_INK_ALPHA = 0.3f
private const val CHIP_BACKGROUND_ALPHA = 0.06f
private const val PILL_CORNER_PERCENT = 50
private const val COMMENTS_DESCRIPTION = "Commentaires sur ce passage"

private val CountFontSize = 10.sp

/** What the mark under a paragraph shows, in the ink of the reader's theme. */
@Immutable
data class BlockMarkState(
    val activity: BlockActivityDto,
    val foreground: Color,
    val showComments: Boolean,
    val showReactions: Boolean,
)

/**
 * The activity of a passage, as a footnote under its paragraph: the reactions as emoji chips that a tap toggles, then
 * the comment count. It sits under the paragraph rather than in the margin, which the reader can narrow to zero.
 */
@Composable
fun BlockMark(
    mark: BlockMarkState,
    onCommentsClick: () -> Unit,
    onToggleReaction: (emoji: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val comments = if (mark.showComments) mark.activity.commentCount else 0L
    val reactions = if (mark.showReactions) mark.activity.reactions else emptyList()

    if (reactions.isEmpty() && comments == 0L) return

    val myReactions = mark.activity.myReactions.toSet()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 5.dp),
    ) {
        // The chips scroll inside a bounded weight, so that many reactions never push the comment count off screen.
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
        ) {
            reactions.forEach { tally ->
                BlockReactionChip(
                    tally = tally,
                    mine = tally.emoji in myReactions,
                    foreground = mark.foreground,
                    onClick = { onToggleReaction(tally.emoji) },
                )
            }
        }

        if (comments > 0) {
            CommentCountMark(count = comments, foreground = mark.foreground, onClick = onCommentsClick)
        }
    }
}

/** A reaction chip: the emoji and its count on a plain background, the count in bold when the reader posted it. */
@Composable
private fun BlockReactionChip(tally: EmojiTallyDto, mine: Boolean, foreground: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(foreground.copy(alpha = CHIP_BACKGROUND_ALPHA))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(text = tally.emoji, fontSize = 11.sp)

        if (tally.count > 0) {
            Spacer(Modifier.width(3.dp))
            Text(
                text = "${tally.count}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = CountFontSize),
                fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                color = foreground.copy(alpha = MARK_INK_ALPHA),
            )
        }
    }
}

@Composable
private fun CommentCountMark(count: Long, foreground: Color, onClick: () -> Unit) {
    val ink = foreground.copy(alpha = MARK_INK_ALPHA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(PILL_CORNER_PERCENT))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.ModeComment,
            contentDescription = COMMENTS_DESCRIPTION,
            tint = ink,
            modifier = Modifier.size(11.dp),
        )

        Spacer(Modifier.width(3.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = CountFontSize),
            color = ink,
        )
    }
}
