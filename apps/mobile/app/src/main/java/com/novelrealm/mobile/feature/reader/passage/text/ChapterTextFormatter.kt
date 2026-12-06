package com.novelrealm.mobile.feature.reader.passage.text

const val NO_BLOCK = -1

private const val WORDS_PER_MINUTE = 220

/**
 * Match the server's Java String.strip whitespace rules, including nonbreaking spaces, to keep block indices aligned.
 */
fun readerBlocks(content: String): List<String> =
    content.split('\n')
        .map { it.trim(Character::isWhitespace) }
        .filter { it.isNotEmpty() }
        .ifEmpty { listOf(content) }

fun wordCount(content: String): Int = content.split(' ', '\n', '\t').count { it.isNotBlank() }

fun readingMinutes(wordCount: Int): Int = (wordCount / WORDS_PER_MINUTE).coerceAtLeast(1)
