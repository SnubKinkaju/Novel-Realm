package com.novelrealm.mobile.feature.reader.quote.selection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK_LENGTH = 30

private val First = Sentence(start = 0, end = 10)
private val Second = Sentence(start = 10, end = 20)
private val Third = Sentence(start = 20, end = BLOCK_LENGTH)

class QuoteSelectionStateTest {

    @Test
    fun aTapOnASentenceBeforeTheSelectionExtendsItsStart() {
        val selection = QuoteSelection(start = Second.start, end = Second.end)

        assertEquals(QuoteSelection(start = First.start, end = Second.end), selection.afterTap(First, 4))
    }

    @Test
    fun aTapOnASentenceAfterTheSelectionExtendsItsEnd() {
        val selection = QuoteSelection(start = Second.start, end = Second.end)

        assertEquals(QuoteSelection(start = Second.start, end = Third.end), selection.afterTap(Third, 25))
    }

    @Test
    fun aTapInsideTheSelectionBringsBackTheNearerBound() {
        val selection = QuoteSelection.wholeBlock(BLOCK_LENGTH)

        assertEquals(QuoteSelection(start = Second.start, end = BLOCK_LENGTH), selection.afterTap(Second, 12))
        assertEquals(QuoteSelection(start = 0, end = Second.end), selection.afterTap(Second, 18))
    }

    @Test
    fun aTapHalfwayBetweenTheBoundsBringsBackTheStart() {
        val selection = QuoteSelection(start = 4, end = 26)

        assertEquals(QuoteSelection(start = Second.start, end = 26), selection.afterTap(Second, 15))
    }

    @Test
    fun theHandlesNeverLetTheBoundsMeetNorLeaveTheBlock() {
        val selection = QuoteSelection(start = 5, end = 15)

        assertEquals(QuoteSelection(start = 14, end = 15), selection.withStart(22))
        assertEquals(QuoteSelection(start = 0, end = 15), selection.withStart(-3))
        assertEquals(QuoteSelection(start = 5, end = 6), selection.withEnd(2, BLOCK_LENGTH))
        assertEquals(QuoteSelection(start = 5, end = BLOCK_LENGTH), selection.withEnd(40, BLOCK_LENGTH))
    }

    @Test
    fun theHandlesOfABlockWithoutTextStayOnItsOnlyOffset() {
        val selection = QuoteSelection.wholeBlock(blockLength = 0)

        assertEquals(QuoteSelection(start = 0, end = 0), selection.withStart(3))
        assertEquals(QuoteSelection(start = 0, end = 0), selection.withEnd(3, blockLength = 0))
    }

    @Test
    fun theWholeBlockSpansTheTextOfTheBlock() {
        assertTrue(QuoteSelection.wholeBlock(BLOCK_LENGTH).isWholeBlock(BLOCK_LENGTH))
        assertFalse(QuoteSelection(start = 1, end = BLOCK_LENGTH).isWholeBlock(BLOCK_LENGTH))
    }

    @Test
    fun theSentenceAtAnOffsetHoldsThatCharacter() {
        val sentences = listOf(First, Second, Third)

        assertEquals(Second, sentences.sentenceAt(Second.start))
        assertEquals(First, sentences.sentenceAt(First.end - 1))
        assertNull(sentences.sentenceAt(BLOCK_LENGTH))
    }

    @Test
    fun aBlankBlockHasNoSentence() {
        assertEquals(emptyList<Sentence>(), splitSentences(" \n "))
    }

    @Test
    fun aBlockWithoutFinalPunctuationIsOneSentence() {
        assertEquals(listOf("Il pleuvait"), sentencesOf("Il pleuvait"))
    }

    @Test
    fun eachSentenceKeepsTheSpacesThatFollowIt() {
        assertEquals(listOf("Il pleut.  ", "Il vente !", "Où ?"), sentencesOf("Il pleut.  Il vente !Où ?"))
    }

    @Test
    fun theTextAfterTheLastPunctuationIsTheLastSentence() {
        assertEquals(listOf("Il pleut. ", "Il vente"), sentencesOf("Il pleut. Il vente"))
    }

    @Test
    fun closingQuotesAndBracketsStayWithTheirSentence() {
        assertEquals(
            listOf("Il a dit « oui.» ", "\"Viens!\" ", "(Puis rien.) ", "Fin."),
            sentencesOf("Il a dit « oui.» \"Viens!\" (Puis rien.) Fin."),
        )
    }

    @Test
    fun anEllipsisCharacterEndsASentence() {
        assertEquals(listOf("Peut-être… ", "Oui."), sentencesOf("Peut-être… Oui."))
    }

    @Test
    fun theSentencesCoverTheWholeBlockOneAfterTheOther() {
        listOf("Quoi... Oui.", "?! Non. Si", "« Viens ! » Il partit.", "M. Dupont arriva.").forEach { text ->
            val sentences = splitSentences(text)

            assertEquals(text, sentences.joinToString("") { text.substring(it.start, it.end) })
            assertEquals(sentences.drop(1).map { it.start }, sentences.dropLast(1).map { it.end })
        }
    }

    private fun sentencesOf(text: String): List<String> =
        splitSentences(text).map { sentence -> text.substring(sentence.start, sentence.end) }
}
