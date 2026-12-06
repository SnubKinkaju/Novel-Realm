package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize
import com.novelrealm.mobile.feature.reader.quote.highlight.ParagraphHighlight

internal class ParagraphSelection(
    val highlight: ParagraphHighlight,
    val onTextLayout: (TextLayoutResult) -> Unit,
    val onPositioned: (LayoutCoordinates) -> Unit,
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
        onPositioned = {
            val origin = it.positionInRoot() + Offset(0f, scroll.value.toFloat())
            paragraph.bounds = Rect(origin, it.size.toSize())
        },
        selectWord = { quote.selectWord(index, it) },
        selectParagraph = { quote.selectParagraph(index) },
    )
}
