package com.novelrealm.mobile.core.data.cardprint.composition

import java.text.BreakIterator
import java.util.Locale

internal fun graphemeRange(text: String, from: Int, until: Int): IntRange {
    val breaks = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
    val start = if (breaks.isBoundary(from)) from else breaks.preceding(from)
    val end = if (breaks.isBoundary(until)) until else breaks.following(until)

    return start until end
}

/** The words of [text] in reading order, punctuation and spaces left out. */
internal fun wordRanges(text: String): List<IntRange> {
    val breaks = BreakIterator.getWordInstance(Locale.FRENCH).apply { setText(text) }
    val words = mutableListOf<IntRange>()
    var start = breaks.first()
    var end = breaks.next()

    while (end != BreakIterator.DONE) {
        if (text.substring(start, end).any(Char::isLetterOrDigit)) words += start until end

        start = end
        end = breaks.next()
    }

    return words
}

/** The word under [offset], or the nearest word after it, else before it. */
internal fun wordAt(words: List<IntRange>, offset: Int): IntRange? =
    words.firstOrNull { offset in it } ?: words.firstOrNull { it.first >= offset } ?: words.lastOrNull()
