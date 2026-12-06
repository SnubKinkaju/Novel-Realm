package com.novelrealm.mobile.feature.reader.passage.text

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterTextFormatterTest {

    @Test
    fun blocksAreTheTrimmedNonBlankLinesAsOnTheServer() {
        val content = listOf("  Il pleuvait.", "", "   ", "Elle attendait.  \r", "La nuit tombait.").joinToString("\n")

        assertEquals(listOf("Il pleuvait.", "Elle attendait.", "La nuit tombait."), readerBlocks(content))
    }

    @Test
    fun nonbreakingSpacesKeepTheSameBlockIndexesAndOffsetsAsTheApi() {
        assertEquals(listOf("\u00a0", "\u202fMot"), readerBlocks(" \u00a0 \n \u202fMot "))
    }

    @Test
    fun aChapterWithoutAnyUsableLineStillReadsAsItsRawContent() {
        val content = " \n \n"

        assertEquals(listOf(content), readerBlocks(content))
    }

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
