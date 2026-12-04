package com.novelrealm.mobile.feature.reader.passage.text

const val NO_BLOCK = -1

private const val WORDS_PER_MINUTE = 220

/**
 * Splits a chapter into blocks exactly as `ChapterBlocks.split` does on the server: each non-blank line, trimmed.
 *
 * Both rules must stay identical, or a block index no longer designates the same text on both sides and a quote or a
 * comment attaches to the wrong paragraph: a change goes here and in `ChapterBlocks` in the same commit. The fallback
 * to the raw content only serves the display, so that a chapter with no usable line still reads.
 */
fun readerBlocks(content: String): List<String> =
    content.split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .ifEmpty { listOf(content) }

fun wordCount(content: String): Int = content.split(' ', '\n', '\t').count { it.isNotBlank() }

fun readingMinutes(wordCount: Int): Int = (wordCount / WORDS_PER_MINUTE).coerceAtLeast(1)
