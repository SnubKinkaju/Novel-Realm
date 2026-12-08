package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import com.novelrealm.mobile.core.ui.emoji.picker.EmojiPickerSheet
import com.novelrealm.mobile.core.ui.emoji.reaction.QuickReactionPopup
import com.novelrealm.mobile.core.ui.emoji.reaction.QuickReactionRequest
import com.novelrealm.mobile.core.ui.emoji.reaction.ReactionAnchor

/** The quick bar open on a paragraph: where it points, and whether it lists the reactions of the paragraph first. */
data class ParagraphReactionBar(val blockIndex: Int, val anchor: ReactionAnchor, val tally: Boolean)

/**
 * Which paragraph shows its quick reaction bar, opened by a double tap or a tap on its reactions, and which one opened
 * the full emoji picker. Held above the paragraphs so that a single one is open at a time.
 */
@Stable
class ParagraphReactionsState {

    var reactionBar by mutableStateOf<ParagraphReactionBar?>(null)
        private set

    var emojiPickerBlock by mutableStateOf<Int?>(null)
        private set

    fun openReactionBar(index: Int, anchor: ReactionAnchor, tally: Boolean = false) {
        reactionBar = ParagraphReactionBar(index, anchor, tally)
    }

    fun closeReactionBar() {
        reactionBar = null
    }

    fun openEmojiPicker(index: Int) {
        reactionBar = null
        emojiPickerBlock = index
    }

    fun closeEmojiPicker() {
        emojiPickerBlock = null
    }
}

/** Switching the reactions off closes the bar or picker left open, and switching them on starts closed. */
@Composable
fun rememberParagraphReactionsState(reactionsShown: Boolean): ParagraphReactionsState =
    remember(reactionsShown) { ParagraphReactionsState() }

/**
 * The quick bar and the picker of the paragraph that opened them. They float over the text, drawn once for the
 * chapter: the paragraphs never move when they open. [targetOf] gives the reactions of a paragraph and what a pick
 * does.
 */
@Composable
internal fun NrAppearance.ParagraphReactionOverlays(
    palette: ReactionPalette,
    reactions: ParagraphReactionsState,
    targetOf: (blockIndex: Int) -> ReactionTarget,
) {
    reactions.reactionBar?.let { bar ->
        val target = targetOf(bar.blockIndex).copy(tally = bar.tally)
        val request = QuickReactionRequest(
            anchor = bar.anchor,
            target = target,
            onMore = { reactions.openEmojiPicker(bar.blockIndex) },
            onDismiss = reactions::closeReactionBar,
        )

        QuickReactionPopup(request, palette)
    }

    reactions.emojiPickerBlock?.let { index ->
        val target = targetOf(index)

        EmojiPickerSheet(palette, target.copy(onPick = { emoji ->
            reactions.closeEmojiPicker()
            target.onPick(emoji)
        }), onDismiss = reactions::closeEmojiPicker)
    }
}
