package com.novelrealm.mobile.core.ui.readertext

/**
 * The paragraphs of a chapter as the server splits them (`ChapterCatalogService.splitBlocks`): its lines, stripped of
 * [isServerWhitespace], the empty ones dropped. Block indexes, offsets and the hashes of passage anchors all count
 * these, so a chapter of blank lines has none.
 */
fun chapterBlocks(content: String): List<String> =
    content.split(LINE_BREAK)
        .map { line -> line.trim(::isServerWhitespace) }
        .filter { it.isNotEmpty() }

/** The paragraphs of a chapter as the reader shows them: [chapterBlocks], or the raw content when it has none. */
fun readerBlocks(content: String): List<String> = chapterBlocks(content).ifEmpty { listOf(content) }

/**
 * `Character.isWhitespace` of the JDK the server runs, which its `String.strip()` applies: the ASCII controls from tab
 * to carriage return, the four information separators, the space, and the Unicode space, line and paragraph separators
 * except the three no-break ones (U+00A0, U+2007, U+202F). Spelled out because Android implements that method on its
 * own, and Kotlin's `isWhitespace` takes the no-break spaces. Judged per char: no code point above U+FFFF is
 * whitespace, so a surrogate never is either.
 */
fun isServerWhitespace(char: Char): Boolean =
    SERVER_WHITESPACE_RANGES.any { char in it } || char in SERVER_WHITESPACE_SEPARATORS

/**
 * The order in which the paragraphs of a chapter opened on the paragraph [block] are worth preparing: that one, those
 * below it, then those above it from the nearest.
 */
fun openingOrder(blocks: List<String>, block: Int): List<Int> {
    if (blocks.isEmpty()) return emptyList()

    val opening = block.coerceIn(blocks.indices)

    return (opening until blocks.size) + (opening - 1 downTo 0)
}

private const val LINE_BREAK = '\n'

private val SERVER_WHITESPACE_RANGES = listOf('\t'..'\r', '\u001C'..' ', '\u2000'..'\u2006', '\u2008'..'\u200A')

private const val SERVER_WHITESPACE_SEPARATORS = "\u1680\u2028\u2029\u205F\u3000"
