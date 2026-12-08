package com.novelrealm.mobile.core.ui.readertext

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterOffsetsTest {
    private val offsets = ChapterOffsets(listOf("abcd", "efghij", "kl"))

    @Test
    fun aPlaceCountsTheCharactersOfTheParagraphsBeforeIt() {
        assertEquals(12L, offsets.total)
        assertEquals(0L, offsets.before(TextAnchor(0, 0)))
        assertEquals(7L, offsets.before(TextAnchor(1, 3)))
        assertEquals(12L, offsets.before(TextAnchor(2, 2)))
    }

    @Test
    fun aCountOfCharactersLeadsBackToItsPlace() {
        assertEquals(TextAnchor(0, 2), offsets.anchorAt(2))
        assertEquals(TextAnchor(1, 3), offsets.anchorAt(7))
        assertEquals(TextAnchor(2, 2), offsets.anchorAt(40))
        assertEquals(TextAnchor(0, 0), offsets.anchorAt(-3))
    }

    @Test
    fun theEndOfAParagraphReadsAsTheStartOfTheNext() {
        assertEquals(TextAnchor(1, 0), offsets.anchorAt(4))
        assertEquals(TextAnchor(2, 0), offsets.anchorAt(10))
    }
}
