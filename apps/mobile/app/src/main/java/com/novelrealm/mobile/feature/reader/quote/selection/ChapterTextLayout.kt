package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection

internal class ParagraphLayout {
    var textLayout by mutableStateOf<TextLayoutResult?>(null)
    var bounds by mutableStateOf(Rect.Zero)

    fun offsetAt(root: Offset): Int? = textLayout?.let { layout ->
        when {
            root.y < bounds.top -> 0
            root.y >= bounds.bottom -> layout.layoutInput.text.length
            else -> layout.getOffsetForPosition(root - bounds.topLeft)
        }
    }

    fun caret(offset: Int, boundary: QuoteBoundary): Rect? = textLayout?.let { layout ->
        val previous = (offset - 1).coerceAtLeast(0)
        val line = layout.getLineForOffset(previous)
        val caret = if (boundary == QuoteBoundary.END && layout.getLineForOffset(offset) != line) {
            val rtl = layout.getBidiRunDirection(previous) == ResolvedTextDirection.Rtl
            val x = if (rtl) layout.getLineLeft(line) else layout.getLineRight(line)
            Rect(x, layout.getLineTop(line), x, layout.getLineBottom(line))
        } else {
            layout.getCursorRect(offset)
        }

        caret.translate(bounds.topLeft)
    }
}

internal class ChapterTextLayout(blockCount: Int) {
    val paragraphs = List(blockCount) { ParagraphLayout() }

    fun wordAt(index: Int, local: Offset): QuoteRange? {
        val layout = paragraphs[index].textLayout ?: return null
        val text = layout.layoutInput.text.text
        val insertion = layout.getOffsetForPosition(local).coerceIn(0, text.length)
        val previous = if (insertion > 0) text.offsetByCodePoints(insertion, -1) else 0
        val tapped = if (insertion > 0 && layout.getBoundingBox(previous).contains(local)) previous else insertion
        val character = (tapped until text.length).firstOrNull { !text[it].isWhitespace() }
            ?: text.indexOfLast { !it.isWhitespace() }

        return if (character < 0) null else {
            val word = layout.getWordBoundary(character)
            QuoteRange.inBlock(index, word.min, maxOf(word.max, text.offsetByCodePoints(character, 1)))
        }
    }

    fun wordEdge(point: QuotePosition, boundary: QuoteBoundary): QuotePosition {
        val layout = paragraphs[point.block].textLayout ?: return point
        val text = layout.layoutInput.text.text
        val index = if (boundary == QuoteBoundary.END && point.offset > 0) {
            text.offsetByCodePoints(point.offset, -1)
        } else point.offset

        return if (index in text.indices && !text[index].isWhitespace()) {
            val word = layout.getWordBoundary(index)
            point.copy(offset = if (boundary == QuoteBoundary.START) word.min else word.max)
        } else point
    }

    fun positionAt(root: Offset): QuotePosition? {
        val index = nearestParagraph(root.y) ?: return null

        return paragraphs[index].offsetAt(root)?.let { QuotePosition(index, it) }
    }

    fun nearestParagraph(y: Float): Int? {
        if (paragraphs.isEmpty()) return null

        val found = paragraphs.binarySearchBy(y) { it.bounds.bottom }
        val index = (if (found >= 0) found else -found - 1).coerceAtMost(paragraphs.lastIndex)
        val above = paragraphs.getOrNull(index - 1)
        val gap = paragraphs[index].bounds.top - y

        return if (above != null && y - above.bounds.bottom < gap) index - 1 else index
    }

    fun caret(point: QuotePosition, boundary: QuoteBoundary): Rect? =
        paragraphs.getOrNull(point.block)?.caret(point.offset, boundary)
}
