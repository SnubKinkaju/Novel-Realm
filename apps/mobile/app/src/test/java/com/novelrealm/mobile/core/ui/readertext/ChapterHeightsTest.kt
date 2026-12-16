package com.novelrealm.mobile.core.ui.readertext

import org.junit.Assert.assertEquals
import org.junit.Test

private const val LINE = 10f
private const val GAP = 5

class ChapterHeightsTest {
    // Ten characters a line: 2, 1 and 3 lines, so items of 20, 15 and 35 pixels.
    private val heights = ChapterHeights(listOf("a".repeat(20), "b".repeat(8), "c".repeat(25)), LINE, 10f) { block ->
        if (block > 0) GAP else 0
    }

    @Test
    fun aParagraphTakesItsGapAndALineForEachTenCharacters() {
        assertEquals(20f, heights.itemHeight(0), 0f)
        assertEquals(15f, heights.itemHeight(1), 0f)
        assertEquals(35f, heights.itemHeight(2), 0f)
    }

    @Test
    fun thePlaceInAParagraphStartsTheLineItFallsOn() {
        assertEquals(TextAnchor(2, 10), heights.anchorAt(2, 14f))
        assertEquals(TextAnchor(2, 20), heights.anchorAt(2, 99f))
        assertEquals(TextAnchor(2, 0), heights.anchorAt(2, -4f))
    }

    @Test
    fun theEndOfTheTextAtTheBottomOfTheScreenLeavesTheLinesAboveIt() {
        // 40 pixels above the end: the last item, 35, then the bottom 5 of the item above, in its only line.
        assertEquals(20L, heights.charactersAtEnd(viewport = 40f))
        assertEquals(0L, heights.charactersAtEnd(viewport = 100f))
    }
}
