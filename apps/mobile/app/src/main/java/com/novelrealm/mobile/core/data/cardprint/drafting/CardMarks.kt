package com.novelrealm.mobile.core.data.cardprint.drafting

import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.QuoteCard

/**
 * Toggles the highlight of [word]: a marked word is unmarked (its run split when it sat inside), a word touching a run
 * joins it. Returns null when the change would make a fourth run, so that the caller refuses it.
 */
internal fun toggleMark(marks: List<CardRange>, word: CardRange, text: String): List<CardRange>? {
    val inside = marks.firstOrNull { it.start <= word.start && word.end <= it.end }
    val next = if (inside != null) {
        marks - inside + listOf(CardRange(inside.start, word.start), CardRange(word.end, inside.end))
    } else {
        join(marks, word, text)
    }

    val runs = next.map { it.trimmedIn(text) }.filter { it.start < it.end }.sortedBy { it.start }

    return runs.takeIf { it.size <= QuoteCard.MAX_MARKS }
}

/** The marks that stay inside the [kept] range, cut at its edges. */
internal fun clipMarks(marks: List<CardRange>, kept: CardRange?): List<CardRange> {
    if (kept == null) return marks

    return marks.mapNotNull { mark ->
        val start = maxOf(mark.start, kept.start)
        val end = minOf(mark.end, kept.end)

        if (start < end) CardRange(start, end) else null
    }
}

private fun join(marks: List<CardRange>, word: CardRange, text: String): List<CardRange> {
    val touching = marks.filter { touches(it, word, text) }
    val start = (touching.map { it.start } + word.start).min()
    val end = (touching.map { it.end } + word.end).max()

    return marks - touching.toSet() + CardRange(start, end)
}

/** Two runs touch when only spaces and punctuation lie between them. */
private fun touches(run: CardRange, word: CardRange, text: String): Boolean {
    val gap = if (run.end <= word.start) run.end until word.start else word.end until run.start

    return gap.isEmpty() || text.substring(gap.first.coerceAtLeast(0), (gap.last + 1).coerceAtMost(text.length))
        .none(Char::isLetterOrDigit)
}

private fun CardRange.trimmedIn(text: String): CardRange {
    var from = start.coerceIn(0, text.length)
    var to = end.coerceIn(from, text.length)

    while (from < to && text[from].isWhitespace()) from++

    while (to > from && text[to - 1].isWhitespace()) to--

    return CardRange(from, to)
}

/**
 * The kept range once the [start] handle, or the end one, is dragged to [offset], snapped to the [words] of the
 * passage; the handles never cross and always keep one word between them.
 */
internal fun movedTrim(words: List<IntRange>, kept: CardRange, start: Boolean, offset: Int): CardRange =
    if (start) movedStart(words, kept, offset) else movedEnd(words, kept, offset)

private fun movedStart(words: List<IntRange>, kept: CardRange, offset: Int): CardRange {
    val word = words.lastOrNull { it.first <= offset } ?: words.firstOrNull()
    val last = words.lastOrNull { it.last < kept.end }

    return if (word == null || last == null) kept else kept.copy(start = minOf(word.first, last.first))
}

private fun movedEnd(words: List<IntRange>, kept: CardRange, offset: Int): CardRange {
    val word = words.firstOrNull { it.last + 1 >= offset } ?: words.lastOrNull()
    val first = words.firstOrNull { it.first >= kept.start }

    return if (word == null || first == null) kept else kept.copy(end = maxOf(word.last + 1, first.last + 1))
}

/** The previous or next word for a handle moved from the keyboard of a screen reader. */
internal fun steppedTrim(words: List<IntRange>, kept: CardRange, start: Boolean, forward: Boolean): CardRange {
    val edge = if (start) kept.start else kept.end
    val target = if (start) {
        if (forward) words.firstOrNull { it.first > edge }?.first else words.lastOrNull { it.first < edge }?.first
    } else {
        if (forward) words.firstOrNull { it.last + 1 > edge }?.let { it.last + 1 }
        else words.lastOrNull { it.last + 1 < edge }?.let { it.last + 1 }
    }

    return movedTrim(words, kept, start, target ?: edge)
}
