package com.novelrealm.mobile.feature.reader.passage.text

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.mobile.core.ui.emoji.EmojiPickerSheet
import com.novelrealm.mobile.core.ui.emoji.ReactionBarInline
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import kotlin.math.roundToInt

private const val HIGHLIGHT_OPACITY = 0.20f

private val HighlightShape = RoundedCornerShape(6.dp)

data class ParagraphContent(
    val index: Int,
    val text: String,
    /** The opacity of its "go to passage" highlight, or null when it is not highlighted. */
    val highlightAlpha: Float?,
    val activity: BlockActivityResponse?,
)

/** What a paragraph lets the reader do; the panel of the text knows which paragraph it is. */
sealed interface ParagraphAction {
    /** The tap of the page, which the paragraph reproduces since it catches its own gestures. */
    data object Tap : ParagraphAction

    data class Measure(val y: Int) : ParagraphAction

    data object OpenThread : ParagraphAction

    data class React(val emoji: String) : ParagraphAction
}

/**
 * A paragraph wrapped with what sits below it: its reaction bar and its activity mark. The wrapper reports the
 * offset, since measured on the text `positionInParent` would give its place in the wrapper, zero.
 */
@Composable
internal fun ParagraphItem(
    paragraph: ParagraphContent,
    display: PageDisplay,
    reactions: ParagraphReactionsState,
    onAction: (ParagraphAction) -> Unit,
) {
    val index = paragraph.index
    val onReact: (String) -> Unit = { emoji -> onAction(ParagraphAction.React(emoji)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                onAction(ParagraphAction.Measure(coordinates.positionInParent().y.roundToInt()))
            },
    ) {
        ParagraphText(paragraph = paragraph, display = display, reactions = reactions, onAction = onAction)

        if (reactions.emojiPickerBlock == index) {
            ParagraphEmojiPicker(reactions = reactions, onReact = onReact)
        }

        // The quick reaction bar comes on top of the marks without replacing them: the reactions already given stay
        // in sight while the reader picks one.
        if (reactions.reactionBarBlock == index) {
            ParagraphReactionBar(index = index, reactions = reactions, onReact = onReact)
        }

        paragraph.activity?.let { activity ->
            BlockMarkRow(
                mark = BlockMarkContent(
                    activity = activity,
                    foreground = display.style.foreground,
                    showComments = display.showInTextComments,
                    showReactions = display.showInTextReactions,
                ),
                onCommentsClick = { onAction(ParagraphAction.OpenThread) },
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
    onAction: (ParagraphAction) -> Unit,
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
                    onTap = { onAction(ParagraphAction.Tap) },
                    onDoubleTap = if (display.showInTextReactions) {
                        { reactions.openReactionBar(paragraph.index) }
                    } else {
                        null
                    },
                    onLongPress = { onAction(ParagraphAction.OpenThread) },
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
