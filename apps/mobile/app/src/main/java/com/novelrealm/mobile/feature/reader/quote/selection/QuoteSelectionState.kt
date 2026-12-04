package com.novelrealm.mobile.feature.reader.quote.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private const val SENTENCE_ENDINGS = ".!?…"
private const val CLOSING_MARKS = "»\"”'’)]"

/** A shorter fragment is a punctuation mark right after a sentence, as in a run of dots: it joins what follows. */
private const val MIN_SENTENCE_LENGTH = 2

/** The longest quote the server accepts. */
internal const val MAX_QUOTE_LENGTH = 500

/** The passage the reader frames in [blockText], the whole block at first. */
@Stable
class QuoteSelectionState(val blockText: String) {

    val sentences: List<Sentence> = splitSentences(blockText)

    var selection by mutableStateOf(QuoteSelection.wholeBlock(blockText.length))
        private set

    val selectedText: String
        get() = blockText.substring(selection.start, selection.end).trim()

    val tooLong: Boolean
        get() = selectedText.length > MAX_QUOTE_LENGTH

    val wholeBlock: Boolean
        get() = selection.isWholeBlock(blockText.length)

    fun select(changed: QuoteSelection) {
        selection = changed
    }

    fun selectWholeBlock() {
        selection = QuoteSelection.wholeBlock(blockText.length)
    }
}

@Composable
fun rememberQuoteSelectionState(blockText: String): QuoteSelectionState =
    remember(blockText) { QuoteSelectionState(blockText) }

/**
 * The bounds of a quote in the text of its block, [end] excluded. They may stop anywhere, mid-sentence included; the
 * handles never let them meet, since an empty quote would have nothing to save.
 */
data class QuoteSelection(val start: Int, val end: Int) {

    fun isWholeBlock(blockLength: Int): Boolean = start == 0 && end == blockLength

    /**
     * A tapped sentence outside the selection extends it to that sentence. A tap inside brings back the nearer bound,
     * which shrinks the selection on the side the reader expects.
     */
    fun afterTap(sentence: Sentence, tappedOffset: Int): QuoteSelection = when {
        sentence.start < start -> copy(start = sentence.start)
        sentence.end > end -> copy(end = sentence.end)
        tappedOffset - start <= end - tappedOffset -> copy(start = sentence.start)
        else -> copy(end = sentence.end)
    }

    // The bounds stay within the block even when it has no text, where they cannot be one character apart.
    fun withStart(offset: Int): QuoteSelection = copy(start = offset.coerceAtMost(end - 1).coerceAtLeast(0))

    fun withEnd(offset: Int, blockLength: Int): QuoteSelection =
        copy(end = offset.coerceAtLeast(start + 1).coerceAtMost(blockLength))

    companion object {
        fun wholeBlock(blockLength: Int): QuoteSelection = QuoteSelection(start = 0, end = blockLength)
    }
}

/** A sentence of a block: its bounds in the text of the block, [end] excluded. */
data class Sentence(val start: Int, val end: Int)

fun List<Sentence>.sentenceAt(offset: Int): Sentence? =
    firstOrNull { sentence -> offset >= sentence.start && offset < sentence.end }

/**
 * Splits a block into the sentences that serve as a selection grid. The grid only helps the gesture: a quote stays
 * anchored by its block and bounds, never by « the third sentence », which would not survive a reformatting of the
 * source.
 *
 * A sentence ends after `.`, `!`, `?` or `…`, the closing quotes and brackets that follow, then the spaces, so that
 * the next one starts on a word. The sentences cover the whole text, one after the other.
 */
fun splitSentences(text: String): List<Sentence> {
    if (text.isBlank()) return emptyList()

    return buildList {
        var start = 0
        var index = 0

        while (index < text.length) {
            if (text[index] !in SENTENCE_ENDINGS) {
                index++
                continue
            }

            val end = sentenceEnd(text, index)

            if (end - start >= MIN_SENTENCE_LENGTH) {
                add(Sentence(start, end))
                start = end
            }

            index = end
        }

        if (start < text.length) add(Sentence(start, text.length))
    }
}

private fun sentenceEnd(text: String, punctuation: Int): Int {
    val afterClosingMarks = skipWhile(text, punctuation + 1) { character -> character in CLOSING_MARKS }

    return skipWhile(text, afterClosingMarks) { character -> character.isWhitespace() }
}

private fun skipWhile(text: String, from: Int, predicate: (Char) -> Boolean): Int {
    var index = from

    while (index < text.length && predicate(text[index])) index++

    return index
}
