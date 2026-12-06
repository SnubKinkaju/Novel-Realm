package com.novelrealm.mobile.core.ui.comment.reaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.ui.comment.thread.ThreadComment
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionCount
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import com.novelrealm.mobile.core.ui.emoji.reaction.QuickReactionRequest
import com.novelrealm.mobile.core.ui.emoji.reaction.QuickReactionStrip

/**
 * The quick reactions of a message laid in place, as the top row of its long-press menu: the reader's usual emojis and
 * a door to the full picker. The « Réagir » button floats the same strip through [ReactionSlot.request].
 */
@Composable
@NonRestartableComposable
internal fun QuickReactions(palette: ReactionPalette, target: ReactionTarget, onMore: () -> Unit,
    modifier: Modifier = Modifier) {
    QuickReactionStrip(palette, target, onMore, modifier)
}

/**
 * Where the reactions plug into a message. The quick strip and the full picker belong to the reaction components; the
 * comment only says whether the strip is open, what it reacts to, and what « more » does.
 */
internal data class ReactionSlot(
    val open: Boolean,
    val onOpenChange: (Boolean) -> Unit,
    val palette: ReactionPalette,
    val target: ReactionTarget,
    val onMore: () -> Unit,
) {
    /** The quick strip floating over the thread from the « Réagir » button, which a pick, « more » or a tap closes. */
    fun request(): QuickReactionRequest = QuickReactionRequest(
        anchor = null,
        target = target,
        onMore = onMore,
        onDismiss = { onOpenChange(false) },
    )
}

/**
 * The reactions of a message as the targets of the reaction components, in tally mode: the quick bar offers the emoji
 * already put first, with their counts, so that joining one is a tap. Without [onToggle] they are only shown.
 */
internal fun ThreadComment.reactionTarget(onToggle: ((emoji: String) -> Unit)?): ReactionTarget = ReactionTarget(
    reactions = reactions.map { ReactionCount(it.emoji, it.count, it.mine) },
    tally = true,
    onPick = onToggle ?: {},
)
