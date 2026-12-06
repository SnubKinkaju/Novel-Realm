package com.novelrealm.mobile.core.ui.mentionpicker

import com.novelrealm.client.model.MentionSuggestionResponse
import java.text.Normalizer

private val CombiningMarks = '̀'..'ͯ'

enum class MatchBand { PREFIX, WORD_START, CONTAINS }

data class PseudoMatch(val start: Int, val end: Int, val band: MatchBand)

/** Fold one character to one character so match offsets still index the original pseudo. */
internal fun foldLetter(letter: Char): Char {
    val decomposed = Normalizer.normalize(letter.toString(), Normalizer.Form.NFD)
    val accentedLetter = decomposed.length > 1 && decomposed.drop(1).all { it in CombiningMarks }

    return (if (accentedLetter) decomposed.first() else letter).lowercaseChar()
}

internal fun fold(text: String): String = String(CharArray(text.length) { foldLetter(text[it]) })

fun matchPseudo(pseudo: String, query: String): PseudoMatch? {
    val folded = fold(query)
    val name = fold(pseudo)

    if (folded.isEmpty()) return null

    val wordStart = wordStarts(pseudo).firstOrNull { name.startsWith(folded, it) }
    val contained = name.indexOf(folded)

    return when {
        name.startsWith(folded) -> PseudoMatch(0, folded.length, MatchBand.PREFIX)
        wordStart != null -> PseudoMatch(wordStart, wordStart + folded.length, MatchBand.WORD_START)
        contained >= 0 -> PseudoMatch(contained, contained + folded.length, MatchBand.CONTAINS)
        else -> null
    }
}

fun narrowSuggestions(suggestions: List<MentionSuggestionResponse>, query: String): List<MentionSuggestionResponse> {
    if (query.isEmpty()) return suggestions

    return suggestions
        .mapNotNull { suggestion -> matchPseudo(suggestion.pseudo, query)?.let { suggestion to it.band } }
        .sortedBy { (_, band) -> band }
        .map { (suggestion, _) -> suggestion }
}

private fun wordStarts(pseudo: String): List<Int> = (1 until pseudo.length).filter { index ->
    val previous = pseudo[index - 1]
    val current = pseudo[index]
    val afterSeparator = current.isLetterOrDigit() && !previous.isLetterOrDigit()
    val camelHump = current.isUpperCase() && (previous.isLowerCase() || previous.isDigit())

    afterSeparator || camelHump
}
