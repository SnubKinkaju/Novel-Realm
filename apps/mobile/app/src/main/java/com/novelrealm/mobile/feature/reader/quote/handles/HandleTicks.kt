package com.novelrealm.mobile.feature.reader.quote.handles

import com.novelrealm.mobile.feature.reader.quote.selection.QuotePosition

internal fun crossesWord(blocks: List<String>, from: QuotePosition, to: QuotePosition): Boolean {
    if (from.block != to.block) return true

    val text = blocks.getOrNull(from.block).orEmpty()
    val start = minOf(from.offset, to.offset).coerceIn(0, text.length)
    val end = maxOf(from.offset, to.offset).coerceIn(0, text.length)

    return (start until end).any { text[it].isWhitespace() }
}
