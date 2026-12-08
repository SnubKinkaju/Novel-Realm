package com.novelrealm.mobile.core.ui.readertext

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderBlocksTest {

    @Test
    fun blocksAreTheTrimmedNonBlankLinesAsOnTheServer() {
        val content = listOf("  Il pleuvait.", "", "   ", "Elle attendait.  \r", "La nuit tombait.").joinToString("\n")

        assertEquals(listOf("Il pleuvait.", "Elle attendait.", "La nuit tombait."), readerBlocks(content))
    }

    @Test
    fun nonbreakingSpacesKeepTheSameBlockIndexesAndOffsetsAsTheApi() {
        assertEquals(listOf(" ", " Mot"), readerBlocks("   \n  Mot "))
    }

    @Test
    fun aChapterWithoutAnyUsableLineStillReadsAsItsRawContent() {
        val content = " \n \n"

        assertEquals(listOf(content), readerBlocks(content))
    }

    @Test
    fun aChapterOpenedAtItsTopWarmsItsParagraphsInOrder() {
        assertEquals(listOf(0, 1, 2), openingOrder(listOf("aaaa", "bbbb", "cccc"), 0))
    }

    @Test
    fun aResumedChapterWarmsFromTheParagraphItOpensOnThenThoseAboveItFromTheNearest() {
        val blocks = listOf("aaaa", "bbbb", "cccc", "dddd")

        assertEquals(listOf(2, 3, 1, 0), openingOrder(blocks, 50))
    }

    @Test
    fun aChapterReadToItsEndWarmsFromItsLastParagraph() {
        assertEquals(listOf(2, 1, 0), openingOrder(listOf("aaaa", "bbbb", "cccc"), 100))
    }
}
