package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private const val HIGHLIGHT_ALPHA = 0.28f

private val HandleDotSize = 13.dp

/** The grip of a handle, far wider than its dot: a 13 dp dot would need a magnifier, a finger wants about 32 dp. */
private val HandleTouchSize = 34.dp
private val HandleTouchRadius = HandleTouchSize / 2

/** A long paragraph scrolls inside the sheet rather than pushing the buttons off screen. */
private val MaxBlockHeight = 260.dp

/**
 * The text of the block with the selection highlighted: a tap on a sentence frames the selection roughly, the two
 * handles adjust it to the character.
 *
 * Compose offers no public way to read the selection of a `SelectionContainer`, and the known workarounds go through
 * the clipboard, which would overwrite the reader's. The handles are therefore our own, placed with the
 * `TextLayoutResult` of the paragraph: `getCursorRect` says where to draw them, `getOffsetForPosition` which
 * character lies under the finger.
 */
@Composable
internal fun SelectableBlockText(
    blockText: String,
    sentences: List<Sentence>,
    selection: QuoteSelection,
    onSelectionChange: (QuoteSelection) -> Unit,
) {
    var layout by remember(blockText) { mutableStateOf<TextLayoutResult?>(null) }
    val currentSelection by rememberUpdatedState(selection)
    val currentOnSelectionChange by rememberUpdatedState(onSelectionChange)
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = HIGHLIGHT_ALPHA)
    val annotated = remember(blockText, selection, highlight) {
        buildAnnotatedString {
            append(blockText)
            addStyle(SpanStyle(background = highlight), selection.start, selection.end)
        }
    }

    Box(
        modifier = Modifier
            .heightIn(max = MaxBlockHeight)
            .verticalScroll(rememberScrollState()),
    ) {
        // The handles live inside the scrolling area, beside the text, so that they follow it when it scrolls. The
        // bottom padding makes room for them: `offset` moves without growing, and the scrolling area clips overflow.
        Box(modifier = Modifier.padding(bottom = HandleTouchRadius)) {
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                onTextLayout = { result -> layout = result },
                modifier = Modifier.pointerInput(sentences) {
                    detectTapGestures { position ->
                        val tapped = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                        val sentence = sentences.sentenceAt(tapped) ?: return@detectTapGestures
                        currentOnSelectionChange(currentSelection.afterTap(sentence, tapped))
                    }
                },
            )

            layout?.let { result ->
                SelectionHandle(
                    layout = result,
                    offset = selection.start,
                    onOffsetChange = { offset -> currentOnSelectionChange(currentSelection.withStart(offset)) },
                )

                SelectionHandle(
                    layout = result,
                    offset = selection.end,
                    onOffsetChange = { offset ->
                        currentOnSelectionChange(currentSelection.withEnd(offset, blockText.length))
                    },
                )
            }
        }
    }
}

/**
 * A handle, hung under the character it marks, since above the line it would hide the word aimed at.
 *
 * The drag works in absolute position rather than by a delta of characters: it notes where the character is when the
 * drag starts, adds the movement of the finger, and asks the layout which character lies there. That is what lets
 * the handle change lines; a count of characters would know nothing of line breaks.
 *
 * The pointer input is not keyed on [offset], which changes with every pixel: restarting the detection on the first
 * movement would cancel the gesture as soon as it began. The caret is read through `rememberUpdatedState` instead.
 */
@Composable
private fun SelectionHandle(layout: TextLayoutResult, offset: Int, onOffsetChange: (Int) -> Unit) {
    val caret = remember(layout, offset) { layout.getCursorRect(offset) }
    val currentCaret by rememberUpdatedState(caret)
    var dragPosition by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (caret.left - HandleTouchRadius.toPx()).roundToInt(),
                    y = (caret.bottom - HandleTouchRadius.toPx()).roundToInt(),
                )
            }
            .size(HandleTouchSize)
            .pointerInput(layout) {
                detectDragGestures(
                    onDragStart = { dragPosition = Offset(currentCaret.left, currentCaret.center.y) },
                ) { change, delta ->
                    // Consumed, or the same gesture would also scroll the paragraph under the handle.
                    change.consume()
                    dragPosition += delta
                    onOffsetChange(layout.getOffsetForPosition(dragPosition))
                }
            },
    ) {
        Box(
            modifier = Modifier
                .size(HandleDotSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}
