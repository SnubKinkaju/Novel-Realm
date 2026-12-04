package com.novelrealm.mobile.ui.reader.chapter.page

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novelrealm.mobile.data.remote.dto.passage.BlockActivityDto
import com.novelrealm.mobile.ui.emoji.EmojiPickerSheet
import com.novelrealm.mobile.ui.emoji.ReactionBarInline
import com.novelrealm.mobile.ui.reader.passage.reaction.BlockMark
import com.novelrealm.mobile.ui.reader.passage.reaction.BlockMarkState
import kotlin.math.roundToInt

private const val HIGHLIGHT_OPACITY = 0.20f

private val HighlightShape = RoundedCornerShape(6.dp)

data class ParagraphContent(
    val index: Int,
    val text: String,
    /** The opacity of its "go to passage" highlight, or null when it is not highlighted. */
    val highlightAlpha: Float?,
    val activity: BlockActivityDto?,
)

/**
 * Which paragraph shows its quick reaction bar, opened by a double tap, and which one opened the full emoji picker.
 * Held above the paragraphs so that a single one is open at a time.
 */
@Stable
class ParagraphReactionsState {

    var reactionBarBlock by mutableStateOf<Int?>(null)
        private set

    var emojiPickerBlock by mutableStateOf<Int?>(null)
        private set

    fun openReactionBar(index: Int) {
        reactionBarBlock = index
    }

    fun closeReactionBar() {
        reactionBarBlock = null
    }

    fun openEmojiPicker(index: Int) {
        reactionBarBlock = null
        emojiPickerBlock = index
    }

    fun closeEmojiPicker() {
        emojiPickerBlock = null
    }
}

/**
 * A paragraph wrapped with what sits below it: its reaction bar and its activity mark. The wrapper reports the
 * offset, since measured on the text `positionInParent` would give its place in the wrapper, zero.
 */
@Composable
internal fun ChapterParagraph(
    paragraph: ParagraphContent,
    display: PageDisplay,
    reactions: ParagraphReactionsState,
    actions: ChapterPageActions,
) {
    val index = paragraph.index
    val onReact: (String) -> Unit = { emoji -> actions.onReactToBlock(index, emoji) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                actions.onBlockOffset(index, coordinates.positionInParent().y.roundToInt())
            },
    ) {
        ParagraphText(paragraph = paragraph, display = display, reactions = reactions, actions = actions)

        if (reactions.emojiPickerBlock == index) {
            ParagraphEmojiPicker(reactions = reactions, onReact = onReact)
        }

        // The quick reaction bar comes on top of the marks without replacing them: the reactions already given stay
        // in sight while the reader picks one.
        if (reactions.reactionBarBlock == index) {
            ParagraphReactionBar(index = index, reactions = reactions, onReact = onReact)
        }

        paragraph.activity?.let { activity ->
            BlockMark(
                mark = BlockMarkState(
                    activity = activity,
                    foreground = display.style.foreground,
                    showComments = display.showInTextComments,
                    showReactions = display.showInTextReactions,
                ),
                onCommentsClick = { actions.onOpenThread(index) },
                onToggleReaction = onReact,
            )
        }
    }
}

/**
 * The paragraph catches its own gestures, so it reproduces the tap of the page. The bar closes on `onPress`, as soon
 * as the finger lands: `onTap` would only fire once the double tap delay is over.
 */
@Composable
private fun ParagraphText(
    paragraph: ParagraphContent,
    display: PageDisplay,
    reactions: ParagraphReactionsState,
    actions: ChapterPageActions,
) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val highlight = paragraph.highlightAlpha?.let { alpha ->
        Modifier.background(color = highlightColor.copy(alpha = HIGHLIGHT_OPACITY * alpha), shape = HighlightShape)
    } ?: Modifier

    Text(
        text = paragraph.text,
        style = display.style.textStyle,
        color = display.style.foreground,
        modifier = Modifier
            .fillMaxWidth()
            .then(highlight)
            .pointerInput(paragraph.index, display.showInTextReactions) {
                detectTapGestures(
                    onPress = { reactions.closeReactionBar() },
                    onTap = { actions.onSurfaceTap() },
                    onDoubleTap = if (display.showInTextReactions) {
                        { reactions.openReactionBar(paragraph.index) }
                    } else {
                        null
                    },
                    onLongPress = { actions.onOpenThread(paragraph.index) },
                )
            },
    )
}

@Composable
private fun ParagraphEmojiPicker(
    reactions: ParagraphReactionsState,
    onReact: (String) -> Unit,
) {
    Dialog(onDismissRequest = reactions::closeEmojiPicker) {
        EmojiPickerSheet(
            onPick = { emoji ->
                reactions.closeEmojiPicker()
                onReact(emoji)
            },
            onClose = reactions::closeEmojiPicker,
        )
    }
}

@Composable
private fun ParagraphReactionBar(
    index: Int,
    reactions: ParagraphReactionsState,
    onReact: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 5.dp),
    ) {
        ReactionBarInline(
            onPick = { emoji ->
                reactions.closeReactionBar()
                onReact(emoji)
            },
            onMore = { reactions.openEmojiPicker(index) },
        )
    }
}
