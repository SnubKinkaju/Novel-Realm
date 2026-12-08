package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.novelrealm.mobile.feature.reader.quote.highlight.ParagraphHighlight

/**
 * What a paragraph of the chapter needs to take part in a selection: the highlight of the part selected, drawn with
 * the layout the page measures for it, and the selection of the whole paragraph that accessibility offers. The page
 * knows where the paragraph is and handles its touches, so the paragraph reports nothing.
 */
internal class ParagraphSelection(
    val highlight: ParagraphHighlight,
    val selectParagraph: () -> Unit,
)

@Composable
internal fun rememberParagraphSelection(quote: QuoteSelectionState, index: Int): ParagraphSelection =
    remember(quote, index) {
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
            selectParagraph = { quote.selectParagraph(index) },
        )
    }
