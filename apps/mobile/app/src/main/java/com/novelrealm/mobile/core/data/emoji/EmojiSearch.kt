package com.novelrealm.mobile.core.data.emoji

import java.text.Normalizer

private const val SCORE_SAME_EMOJI = 6
private const val SCORE_EXACT_NAME = 5
private const val SCORE_NAME_PREFIX = 4
private const val SCORE_KEYWORD_PREFIX = 3
private const val SCORE_ENGLISH_PREFIX = 2
private const val SCORE_SUBSTRING = 1

private val COMBINING_MARKS = Regex("\\p{Mn}+")
private val WORD_SEPARATORS = Regex("[^\\p{L}\\p{N}+]+")

/** A query and the emoji it found, best first. */
data class EmojiSearchResult(val query: String = "", val entries: List<EmojiEntry> = emptyList())

/**
 * Finds emoji by their French name and keywords, then their English name, ignoring case and accents: « coeur » finds
 * « cœur », « fete » finds « fête ». A pasted emoji finds itself. Ties go to the emoji the reader uses most, then to
 * the shortest name, the plainest emoji of a family, then to the catalog order.
 */
class EmojiSearch(private val catalog: EmojiCatalog) {

    private val index: List<IndexedEmoji> by lazy { catalog.entries.map(::IndexedEmoji) }

    fun search(query: String, frequent: List<String>): EmojiSearchResult {
        val normalized = normalizeForSearch(query)

        if (normalized.isEmpty()) return EmojiSearchResult(query)

        val rank = frequent.withIndex().associate { (position, emoji) -> emoji to position }
        val terms = normalized.split(' ').filter { it.isNotEmpty() }
        val found = index.mapIndexedNotNull { order, indexed ->
            indexed.score(query.trim(), normalized, terms).takeIf { it > 0 }?.let { Match(indexed.entry, it, order) }
        }

        val sorted = found.sortedWith(
            compareByDescending<Match> { it.score }
                .thenBy { rank[it.entry.emoji] ?: Int.MAX_VALUE }
                .thenBy { it.entry.name.length }
                .thenBy { it.order },
        )

        return EmojiSearchResult(query, sorted.map { it.entry })
    }

    private data class Match(val entry: EmojiEntry, val score: Int, val order: Int)
}

private class IndexedEmoji(val entry: EmojiEntry) {
    private val name = normalizeForSearch(entry.name)
    private val nameWords = words(name)
    private val frenchText = normalizeForSearch((listOf(entry.name) + entry.keywords).joinToString(" "))
    private val frenchWords = words(frenchText)
    private val englishText = normalizeForSearch(entry.englishName)
    private val englishWords = words(englishText)

    fun score(raw: String, query: String, terms: List<String>): Int = when {
        raw == entry.emoji || raw in entry.variants -> SCORE_SAME_EMOJI
        name == query || englishText == query -> SCORE_EXACT_NAME
        terms.prefixAll(nameWords) -> SCORE_NAME_PREFIX
        terms.prefixAll(frenchWords) -> SCORE_KEYWORD_PREFIX
        terms.prefixAll(englishWords) -> SCORE_ENGLISH_PREFIX
        query in frenchText || query in englishText -> SCORE_SUBSTRING
        else -> 0
    }

    private fun words(text: String) = text.split(WORD_SEPARATORS).filter { it.isNotEmpty() }

    private fun List<String>.prefixAll(words: List<String>) = all { term -> words.any { it.startsWith(term) } }
}

/** Lower case, without accents and with straight apostrophes: what the reader types and what the names say meet. */
internal fun normalizeForSearch(text: String): String {
    val decomposed = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)

    return COMBINING_MARKS.replace(decomposed, "").replace('’', '\'').replace("œ", "oe").replace("æ", "ae")
}
