package com.novelrealm.mobile.core.ui.readertext

/**
 * The paragraphs of a chapter as the reader shows them. Match the server's Java String.strip whitespace rules,
 * including nonbreaking spaces, to keep block indices aligned.
 */
fun readerBlocks(content: String): List<String> =
    content.split('\n')
        .map { it.trim(Character::isWhitespace) }
        .filter { it.isNotEmpty() }
        .ifEmpty { listOf(content) }

/**
 * The order in which the paragraphs of a chapter opened at [percent] of its text are worth preparing: the one the
 * reader opens on, those below it, then those above it from the nearest. The paragraph is estimated from the
 * characters before it, as a percentage of the chapter's.
 */
fun openingOrder(blocks: List<String>, percent: Int): List<Int> {
    val total = blocks.sumOf { it.length }
    val target = total.toLong() * percent.coerceIn(0, FULL_PERCENT) / FULL_PERCENT
    var before = 0L
    var opening = blocks.indices.lastOrNull() ?: return emptyList()

    for ((index, block) in blocks.withIndex()) {
        if (before + block.length > target) {
            opening = index
            break
        }

        before += block.length
    }

    return (opening until blocks.size) + (opening - 1 downTo 0)
}

private const val FULL_PERCENT = 100
