package com.novelrealm.mobile.feature.reader.passage.text

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterTextFormatterTest {

    @Test
    fun wordsAreSeparatedBySpacesLineBreaksAndTabs() {
        assertEquals(5, wordCount("Il  pleuvait\nsur\tla ville "))
    }

    @Test
    fun theReadingTimeCountsTwoHundredTwentyWordsAMinuteAndNeverLessThanOne() {
        assertEquals(1, readingMinutes(10))
        assertEquals(1, readingMinutes(439))
        assertEquals(2, readingMinutes(440))
    }
}
