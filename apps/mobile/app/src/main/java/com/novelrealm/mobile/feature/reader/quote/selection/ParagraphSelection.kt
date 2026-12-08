package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.spatial.RelativeLayoutBounds
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import com.novelrealm.mobile.feature.reader.quote.highlight.ParagraphHighlight

/**
 * What a paragraph of the chapter needs to take part in a selection. Its bounds, in the chapter scrolled to its top,
 * do not change while the chapter scrolls: [onPlaced] measures them when the paragraph is placed again, a new layout
 * of the chapter, and [onMoved] once a move of what holds it settles, such as the slide of the screen that opens.
 */
internal class ParagraphSelection(
    val highlight: ParagraphHighlight,
    val onTextLayout: (TextLayoutResult) -> Unit,
    val onPlaced: (LayoutCoordinates) -> Unit,
    val onMoved: (RelativeLayoutBounds) -> Unit,
    val selectWord: (Offset) -> Boolean,
    val selectParagraph: () -> Unit,
)

@Composable
internal fun rememberParagraphSelection(
    quote: QuoteSelectionState,
    scroll: ScrollState,
    index: Int,
): ParagraphSelection = remember(quote, scroll, index) {
    val paragraph = quote.layout.paragraphs[index]
    val length = quote.blocks[index].length
    val offsets by derivedStateOf { quote.drawn?.offsetsIn(index, length) ?: IntRange.EMPTY }

    ParagraphSelection(
        highlight = ParagraphHighlight(
            motion = quote.motion,
            layout = { paragraph.textLayout },
            offsets = { offsets },
            origin = { quote.motion.origin?.minus(paragraph.bounds.topLeft) },
        ),
        onTextLayout = { paragraph.textLayout = it },
        onPlaced = { paragraph.bounds = scrolledToTop(it.positionInRoot(), it.size.toSize(), scroll) },
        onMoved = {
            val size = IntSize(it.width, it.height).toSize()

            paragraph.bounds = scrolledToTop(it.positionInRoot.toOffset(), size, scroll)
        },
        selectWord = { quote.selectWord(index, it) },
        selectParagraph = { quote.selectParagraph(index) },
    )
}

private fun scrolledToTop(inRoot: Offset, size: Size, scroll: ScrollState): Rect =
    Rect(inRoot + Offset(0f, scroll.value.toFloat()), size)
