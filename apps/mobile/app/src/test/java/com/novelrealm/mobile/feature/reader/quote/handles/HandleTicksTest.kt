package com.novelrealm.mobile.feature.reader.quote.handles

import com.novelrealm.mobile.feature.reader.quote.selection.QuotePosition
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandleTicksTest {
    private val blocks = listOf("La marée monte.", "Ardent dort.")

    @Test
    fun movingWithinAWordStaysSilent() {
        assertFalse(crossesWord(blocks, QuotePosition(0, 3), QuotePosition(0, 7)))
        assertFalse(crossesWord(blocks, QuotePosition(0, 7), QuotePosition(0, 3)))
    }

    @Test
    fun passingTheGapBetweenTwoWordsTicksInEitherDirection() {
        assertTrue(crossesWord(blocks, QuotePosition(0, 7), QuotePosition(0, 9)))
        assertTrue(crossesWord(blocks, QuotePosition(0, 9), QuotePosition(0, 2)))
    }

    @Test
    fun reachingAnotherParagraphTicks() {
        assertTrue(crossesWord(blocks, QuotePosition(0, 14), QuotePosition(1, 0)))
    }

    @Test
    fun aStationaryHandleOrAnUnknownParagraphStaysSilent() {
        assertFalse(crossesWord(blocks, QuotePosition(1, 4), QuotePosition(1, 4)))
        assertFalse(crossesWord(blocks, QuotePosition(5, 0), QuotePosition(5, 3)))
    }
}
