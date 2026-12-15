package com.novelrealm.mobile.core.ui.readertext

import com.novelrealm.mobile.core.data.anchor.AnchorVectors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun aChapterWithoutAnyUsableLineHasNoParagraphToAnchor() {
        val blankLines = listOf(" ", "\u3000", "\t\r", "").joinToString("\n")

        assertEquals(emptyList<String>(), chapterBlocks(blankLines))
        assertEquals(emptyList<String>(), chapterBlocks(""))
    }

    @Test
    fun everyChapterOfTheGoldenVectorsSplitsIntoTheServerBlocks() {
        val chapters = AnchorVectors.read().chapters

        assertTrue(chapters.isNotEmpty())
        chapters.forEach { chapter -> assertEquals(chapter.name, chapter.blocks, chapterBlocks(chapter.content)) }
    }

    @Test
    fun theReaderShowsTheServerBlocksOfEveryChapterThatHasSome() {
        val chapters = AnchorVectors.read().chapters.filter { it.blocks.isNotEmpty() }

        chapters.forEach { chapter -> assertEquals(chapter.name, chapter.blocks, readerBlocks(chapter.content)) }
    }

    @Test
    fun serverWhitespaceIsTheWhitespaceOfTheJdk() {
        val everyChar = Char.MIN_VALUE..Char.MAX_VALUE
        val differences = everyChar.filter { Character.isWhitespace(it) != isServerWhitespace(it) }

        assertEquals(emptyList<Char>(), differences)
    }

    @Test
    fun noBreakSpacesAndTheMongolianVowelSeparatorAreNotStripped() {
        val content = "\u00A0a\u2007\n\u3000\u202Fb\u180E\u2028"

        assertEquals(listOf("\u00A0a\u2007", "\u202Fb\u180E"), chapterBlocks(content))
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
