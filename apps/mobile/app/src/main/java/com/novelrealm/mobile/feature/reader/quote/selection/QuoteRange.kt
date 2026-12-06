package com.novelrealm.mobile.feature.reader.quote.selection

import com.novelrealm.client.model.CreateQuoteRequest

internal const val MAX_QUOTE_LENGTH = 500

data class QuotePosition(val block: Int, val offset: Int) : Comparable<QuotePosition> {
    override fun compareTo(other: QuotePosition): Int =
        compareValuesBy(this, other, QuotePosition::block, QuotePosition::offset)
}

enum class QuoteBoundary { START, END }

/** Offsets count UTF-16 units in their respective paragraphs. The ending offset is exclusive. */
data class QuoteRange(val start: QuotePosition, val end: QuotePosition) {

    fun fits(blocks: List<String>): Boolean {
        if (start.block !in blocks.indices || end.block !in blocks.indices) return false

        val first = blocks[start.block]
        val last = blocks[end.block]
        val validStart = start.offset in first.indices && first.isCharacterBoundary(start.offset)
        val validEnd = end.offset in 1..last.length && last.isCharacterBoundary(end.offset)

        return start < end && validStart && validEnd
    }

    fun offsetsIn(block: Int, length: Int): IntRange {
        if (block !in start.block..end.block) return IntRange.EMPTY

        val from = if (block == start.block) start.offset else 0
        val to = if (block == end.block) end.offset else length

        return from until to
    }

    fun textIn(blocks: List<String>): String = buildString {
        for (index in start.block..end.block) {
            if (index > start.block) append("\n\n")

            val offsets = offsetsIn(index, blocks[index].length)
            append(blocks[index], offsets.first, offsets.last + 1)
        }
    }

    fun move(boundary: QuoteBoundary, target: QuotePosition, blocks: List<String>): QuoteRange {
        val text = blocks[target.block]
        val offset = text.selectionOffset(target.offset, boundary)
        val point = target.copy(offset = offset)

        return when (boundary) {
            QuoteBoundary.START -> {
                val lastStart = end.copy(offset = blocks[end.block].offsetByCodePoints(end.offset, -1))
                val next = if (offset == text.length) QuotePosition(target.block + 1, 0) else point
                copy(start = minOf(next, lastStart))
            }
            QuoteBoundary.END -> {
                val firstEnd = start.copy(offset = blocks[start.block].offsetByCodePoints(start.offset, 1))
                val previous = if (offset == 0 && target.block > 0) {
                    QuotePosition(target.block - 1, blocks[target.block - 1].length)
                } else {
                    point
                }

                copy(end = maxOf(previous, firstEnd))
            }
        }
    }

    companion object {
        fun inBlock(block: Int, start: Int, end: Int): QuoteRange =
            QuoteRange(QuotePosition(block, start), QuotePosition(block, end))
    }
}

private fun String.isCharacterBoundary(offset: Int): Boolean =
    offset !in 1 until length || !Character.isSurrogatePair(this[offset - 1], this[offset])

private fun String.selectionOffset(requested: Int, boundary: QuoteBoundary): Int {
    val offset = requested.coerceIn(0, length)

    if (isCharacterBoundary(offset)) return offset

    return if (boundary == QuoteBoundary.START) offset - 1 else offset + 1
}

/** The request that keeps this range as a quote, as the server anchors it. */
internal fun QuoteRange.toRequest(): CreateQuoteRequest = CreateQuoteRequest(
    blockIndex = start.block,
    startOffset = start.offset,
    endOffset = end.offset,
    endBlockIndex = end.block.takeIf { it != start.block },
)
