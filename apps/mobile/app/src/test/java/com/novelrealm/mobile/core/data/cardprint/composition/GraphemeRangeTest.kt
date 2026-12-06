package com.novelrealm.mobile.core.data.cardprint.composition

import org.junit.Assert.assertEquals
import org.junit.Test

class GraphemeRangeTest {
    @Test
    fun expandsEmphasisAcrossAnEmojiJoinerAndCombiningAccent() {
        val astronaut = "👩🏽‍🚀"
        val text = "à" + astronaut + "e\u0301."

        assertEquals(1 until 1 + astronaut.length, graphemeRange(text, 2, 4))

        val accent = 1 + astronaut.length
        assertEquals(accent until accent + 2, graphemeRange(text, accent + 1, accent + 2))
    }
}
