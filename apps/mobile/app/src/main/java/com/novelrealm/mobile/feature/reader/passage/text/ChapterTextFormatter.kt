package com.novelrealm.mobile.feature.reader.passage.text

const val NO_BLOCK = -1

private const val WORDS_PER_MINUTE = 220

/** Counts the words in one pass: splitting a chapter into a list of its words costs its length in garbage. */
fun wordCount(content: String): Int {
    var words = 0
    var counted = false

    for (character in content) {
        when {
            character == ' ' || character == '\n' || character == '\t' -> counted = false
            !counted && !character.isWhitespace() -> {
                words++
                counted = true
            }
        }
    }

    return words
}

fun readingMinutes(wordCount: Int): Int = (wordCount / WORDS_PER_MINUTE).coerceAtLeast(1)
