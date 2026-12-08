package com.novelrealm.mobile.core.ui.readertext

/** A place in the text of a chapter: a paragraph, and an offset in its UTF-16 characters, which no reflow moves. */
data class TextAnchor(val block: Int, val offset: Int)

/**
 * The lengths of the paragraphs of a chapter added up, which turn a place in its text into the characters before it,
 * and a number of characters back into a place: the reader finds where to open a chapter without knowing its height.
 */
class ChapterOffsets(blocks: List<String>) {

    private val starts = LongArray(blocks.size + 1).also { starts ->
        for (index in blocks.indices) starts[index + 1] = starts[index] + blocks[index].length
    }

    val blockCount: Int get() = starts.size - 1

    val total: Long get() = starts.last()

    fun length(block: Int): Int = (starts[block + 1] - starts[block]).toInt()

    /** The characters of the chapter before [anchor]. */
    fun before(anchor: TextAnchor): Long =
        if (blockCount == 0) 0L else starts[anchor.block.coerceIn(0, blockCount - 1)] + anchor.offset

    /** The place [characters] into the text; a place at the very end of a paragraph reads as the start of the next. */
    fun anchorAt(characters: Long): TextAnchor {
        if (blockCount <= 0) return TextAnchor(0, 0)

        val target = characters.coerceIn(0L, total)
        var block = starts.indexOfLast { it <= target }.coerceIn(0, blockCount - 1)

        if (target - starts[block] >= length(block) && block < blockCount - 1) block++

        return TextAnchor(block, (target - starts[block]).toInt().coerceIn(0, length(block)))
    }
}
