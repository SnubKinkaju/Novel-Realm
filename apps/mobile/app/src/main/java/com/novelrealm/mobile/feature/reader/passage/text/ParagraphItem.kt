package com.novelrealm.mobile.feature.reader.passage.text

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.BlockActivityResponse
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.rememberEntrance
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.ui.emoji.reaction.ReactionAnchor
import com.novelrealm.mobile.feature.reader.page.PageDisplay
import com.novelrealm.mobile.feature.reader.quote.selection.ParagraphSelection
import com.novelrealm.mobile.feature.reader.quote.selection.SelectableBlockText
import kotlin.math.roundToInt

private const val HIGHLIGHT_OPACITY = 0.20f

/** Below this opacity a fading highlight is no longer drawn. */
private const val VISIBLE_HIGHLIGHT_ALPHA = 0.01f

private val HighlightShape = NrShape.small

/** Half a line of text: the quick bar opened by a double tap leaves the touched line readable. */
private val TouchedLineHalfHeight = 14.dp

/**
 * Immutable so that a paragraph whose content did not change skips its recomposition: its selection is remembered per
 * paragraph and its activity is a value the reducers replace, never mutate.
 */
@Immutable
internal data class ParagraphContent(
    val index: Int,
    val text: String,
    val selection: ParagraphSelection,
    /** The opacity of its "go to passage" highlight, read while drawing; null when it is not highlighted. */
    val highlight: (() -> Float)?,
    val activity: BlockActivityResponse?,
    /** Whether the page waits for the offset of a requested passage, the only reason to report it. */
    val measured: Boolean,
)

/** What a paragraph lets the reader do; the panel of the text knows which paragraph it is. */
sealed interface ParagraphAction {
    /** The tap of the page, which the paragraph reproduces since it catches its own gestures. */
    data object Tap : ParagraphAction

    data class Measure(val y: Int) : ParagraphAction

    data object OpenThread : ParagraphAction
}

/**
 * A paragraph wrapped with what sits below it: its marks, at its bottom right so that the text keeps the full width
 * of the page whether it was commented or not. Marks that arrive after the paragraph was drawn fade in rather than
 * pop. The quick bar and the picker float over the text, drawn by the panel. The wrapper reports the offset, since
 * measured on the text `positionInParent` would give its place in the wrapper, zero.
 */
@Composable
internal fun ParagraphItem(
    paragraph: ParagraphContent,
    display: PageDisplay,
    reactions: ParagraphReactionsState,
    onAction: (ParagraphAction) -> Unit,
) {
    val index = paragraph.index
    val marksArriveLate = remember { paragraph.activity == null }

    val measure = if (paragraph.measured) {
        Modifier.onGloballyPositioned { coordinates ->
            onAction(ParagraphAction.Measure(coordinates.positionInParent().y.roundToInt()))
        }
    } else Modifier

    Column(modifier = Modifier.fillMaxWidth().then(measure)) {
        ParagraphText(paragraph, display, reactions, onAction)

        paragraph.activity?.let { activity ->
            val entrance = rememberEntrance(arriving = marksArriveLate, owner = display.style.appearance)

            Box(Modifier.graphicsLayer { alpha = entrance.value }) {
                ParagraphMarks(
                    activity = activity,
                    display = display,
                    onOpenReactions = { anchor -> reactions.openReactionBar(index, anchor, tally = true) },
                    onOpenThread = { onAction(ParagraphAction.OpenThread) },
                )
            }
        }
    }
}

/**
 * The paragraph catches its own gestures, so it reproduces the tap of the page. A double tap opens the quick bar over
 * the touched line; the bar is a popup that takes the next tap, so closing it never toggles the reader's bars. A long
 * press opens the discussion of the paragraph; without the discussions in the text, it selects the word under the
 * finger instead, since no discussion is there to quote from.
 */
@Composable
private fun ParagraphText(
    paragraph: ParagraphContent,
    display: PageDisplay,
    reactions: ParagraphReactionsState,
    onAction: (ParagraphAction) -> Unit,
) {
    val highlightColor = MaterialTheme.colorScheme.primary
    val haptic = rememberNrHaptics()
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val highlight = paragraph.highlight?.let { alpha -> Modifier.passageHighlight(highlightColor, alpha) } ?: Modifier

    SelectableBlockText(
        text = paragraph.text,
        selection = paragraph.selection,
        style = display.style,
        modifier = Modifier
            .fillMaxWidth()
            .then(highlight)
            .onPlaced { coordinates.value = it }
            .longPressSemantics(display.showInTextComments, paragraph.selection) {
                onAction(ParagraphAction.OpenThread)
            }
            .pointerInput(paragraph.selection, display.showInTextReactions, display.showInTextComments) {
                detectTapGestures(
                    onTap = { onAction(ParagraphAction.Tap) },
                    onDoubleTap = if (display.showInTextReactions) {
                        { position ->
                            coordinates.value?.let { layout ->
                                haptic.tick()
                                reactions.openReactionBar(paragraph.index, touchAnchor(layout, position, this))
                            }
                        }
                    } else {
                        null
                    },
                    onLongPress = { position ->
                        if (display.showInTextComments) {
                            haptic.longPress()
                            onAction(ParagraphAction.OpenThread)
                        } else if (paragraph.selection.selectWord(position)) {
                            haptic.longPress()
                        }
                    },
                )
            },
    )
}

/**
 * A long press opens the comments of the paragraph, whose « Citer » starts a quote. With the discussions hidden from
 * the text there are no comments to open, so it selects the paragraph to quote instead.
 */
private fun Modifier.longPressSemantics(opensThread: Boolean, selection: ParagraphSelection, onOpenThread: () -> Unit) =
    semantics {
        if (opensThread) {
            onLongClick("Ouvrir les commentaires") {
                onOpenThread()
                true
            }
        } else {
            onLongClick("Sélectionner le paragraphe") {
                selection.selectParagraph()
                true
            }
        }
    }

private fun Modifier.passageHighlight(color: Color, alpha: () -> Float) = drawBehind {
    val opacity = alpha()

    if (opacity > VISIBLE_HIGHLIGHT_ALPHA) {
        drawOutline(HighlightShape.createOutline(size, layoutDirection, this), color.copy(HIGHLIGHT_OPACITY * opacity))
    }
}

private fun touchAnchor(layout: LayoutCoordinates, position: Offset, density: Density): ReactionAnchor {
    val point = layout.localToWindow(position)

    val halfLine = with(density) { TouchedLineHalfHeight.roundToPx() }

    return ReactionAnchor(point.x.roundToInt(), point.y.roundToInt(), halfLine)
}
