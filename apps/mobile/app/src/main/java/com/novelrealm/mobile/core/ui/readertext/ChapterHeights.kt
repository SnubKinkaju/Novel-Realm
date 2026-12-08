package com.novelrealm.mobile.core.ui.readertext

import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.ceil
import kotlin.math.floor

/** The paragraphs among the last ones of a chapter whose longest one tells how many characters a line holds. */
private const val CALIBRATION_BLOCKS = 20

/** Below this many lines, a paragraph says little of how many characters a line holds. */
private const val CALIBRATION_LINES = 3

/** The share of its last line a paragraph fills, on average. */
private const val LAST_LINE_SHARE = 0.5f

private const val FULL_PERCENT = 100

/**
 * The heights of the paragraphs of a chapter in its list, estimated from their lengths, for what the list never
 * measures without composing it: [charactersPerLine], [lineHeight] and the gap above each paragraph, [gapAbove].
 * Only a share of the whole chapter rests on them, never a place on screen, which the page measures.
 */
class ChapterHeights(
    private val blocks: List<String>,
    private val lineHeight: Float,
    private val charactersPerLine: Float,
    private val gapAbove: (Int) -> Int,
) {
    private val offsets = ChapterOffsets(blocks)

    private fun lines(block: Int): Int = ceil(blocks[block].length / charactersPerLine).toInt().coerceAtLeast(1)

    /** The height of the item of [block]: its gap and its text, without the marks some paragraphs carry. */
    fun itemHeight(block: Int): Float = gapAbove(block) + lines(block) * lineHeight

    /** The place [y] pixels below the top of the text of [block]. */
    fun anchorAt(block: Int, y: Float): TextAnchor {
        val line = floor(y.coerceAtLeast(0f) / lineHeight).toInt().coerceIn(0, lines(block) - 1)

        return TextAnchor(block, (line * charactersPerLine).toInt().coerceIn(0, blocks[block].length))
    }

    /**
     * The characters above the first line on a screen [viewport] pixels high whose bottom shows the end of the text:
     * none when the whole text fits on it.
     */
    fun charactersAtEnd(viewport: Float): Long {
        var height = 0f

        for (block in blocks.indices.reversed()) {
            val item = itemHeight(block)

            if (height + item >= viewport) return offsets.before(anchorAt(block, height + item - viewport -
                gapAbove(block)))

            height += item
        }

        return 0L
    }

    /**
     * The place a percentage saved by the reader before it showed a chapter as a list names: the share of the page
     * scrolled when the chapter was one column under a heading [headingHeight] pixels high, its end at the bottom of a
     * screen [viewport] pixels high at 100. Null names the top of the chapter.
     */
    fun pixelAnchor(percent: Int, headingHeight: Float, viewport: Float): TextAnchor? {
        val total = headingHeight + blocks.indices.sumOf { itemHeight(it).toDouble() }.toFloat()
        val target = (total - viewport).coerceAtLeast(0f) * percent.coerceIn(0, FULL_PERCENT) / FULL_PERCENT

        return if (target < headingHeight) null else anchorBelow(target - headingHeight)
    }

    /** The place [y] pixels below the top of the first paragraph. */
    private fun anchorBelow(y: Float): TextAnchor {
        var top = 0f

        for (block in blocks.indices) {
            val item = itemHeight(block)

            if (top + item > y) return anchorAt(block, y - top - gapAbove(block))

            top += item
        }

        return TextAnchor(blocks.lastIndex, blocks.last().length)
    }
}

/**
 * The heights of the paragraphs of [blocks], the characters a line holds read from the longest of their last
 * paragraphs, laid out by [layout] at the width of the page.
 */
fun chapterHeights(
    blocks: List<String>,
    lineHeight: Float,
    gapAbove: (Int) -> Int,
    layout: (Int) -> TextLayoutResult?,
): ChapterHeights {
    val sample = (blocks.lastIndex downTo (blocks.size - CALIBRATION_BLOCKS).coerceAtLeast(0))
        .maxByOrNull { blocks[it].length }
    val lines = sample?.let(layout)?.lineCount ?: 0
    val perLine = when {
        sample == null -> 1f
        lines >= CALIBRATION_LINES -> blocks[sample].length / (lines - LAST_LINE_SHARE)
        else -> blocks[sample].length.toFloat()
    }

    return ChapterHeights(blocks, lineHeight, perLine.coerceAtLeast(1f), gapAbove)
}
