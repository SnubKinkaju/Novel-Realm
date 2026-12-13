package com.novelrealm.mobile.feature.reader.quote.handles

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.round
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteAction
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteBoundary
import com.novelrealm.mobile.feature.reader.quote.selection.QuotePosition
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange
import java.text.BreakIterator

@Composable
internal fun HandleAccessibility(viewport: SelectionViewportState) {
    val quote = viewport.quote
    val range = quote.range ?: return
    val density = LocalDensity.current
    val previousWord = stringResource(R.string.reader_quote_previous_word_action)
    val nextWord = stringResource(R.string.reader_quote_next_word_action)
    Box(Modifier.fillMaxSize()) {
        QuoteBoundary.entries.forEach { boundary ->
            val target = with(density) {
                viewport.handle(boundary)?.target(SelectionHandleDiameter.toPx() / 2, NrSize.touch.toPx() / 2,
                    viewport.bounds)
            }

            if (target != null) {
                val steps = listOf(false, true).mapNotNull { forward ->
                    val moved = range.byWord(quote.blocks, boundary, forward) ?: return@mapNotNull null
                    CustomAccessibilityAction(if (forward) nextWord else previousWord) {
                        quote.onAction(ChapterQuoteAction.Select(moved))
                        true
                    }
                }

                AccessibleHandle(boundary, target.topLeft, steps)
            }
        }
    }
}

@Composable
private fun AccessibleHandle(boundary: QuoteBoundary, corner: Offset, steps: List<CustomAccessibilityAction>) {
    val description = stringResource(if (boundary == QuoteBoundary.START)
        R.string.reader_quote_selection_start_description else R.string.reader_quote_selection_end_description)
    Spacer(Modifier.offset { corner.round() }.size(NrSize.touch).semantics {
        contentDescription = description
        customActions = steps
    })
}

/** Word selection must also work in languages that do not separate words with spaces. */
internal fun QuoteRange.byWord(blocks: List<String>, boundary: QuoteBoundary, forward: Boolean): QuoteRange? {
    val point = if (boundary == QuoteBoundary.START) start else end
    val indices = if (forward) point.block..blocks.lastIndex else point.block downTo 0

    for (index in indices) {
        val text = blocks[index]
        val positions = wordEdges(text, boundary)
        val offset = if (forward) positions.firstOrNull { index != point.block || it > point.offset }
        else positions.lastOrNull { index != point.block || it < point.offset }

        if (offset != null) return move(boundary, QuotePosition(index, offset), blocks).takeUnless { it == this }
    }

    return null
}

private fun wordEdges(text: String, boundary: QuoteBoundary): List<Int> = buildList {
    val iterator = BreakIterator.getWordInstance().apply { setText(text) }
    var start = iterator.first()
    var end = iterator.next()

    while (end != BreakIterator.DONE) {
        val word = text.substring(start, end).codePoints().anyMatch {
            Character.isLetterOrDigit(it) || Character.getType(it) == Character.OTHER_SYMBOL.toInt()
        }

        if (word) add(if (boundary == QuoteBoundary.START) start else end)
        start = end
        end = iterator.next()
    }
}
