package com.novelrealm.mobile.core.data.anchor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterAnchorsTest {

    @Test
    fun theAnchorOfAParagraphHoldsTheHashesOfItsNeighbours() {
        val anchors = chapter(ALPHA, BRAVO, CHARLIE)

        assertEquals(AnchorTrio(blockHash(BRAVO), blockHash(ALPHA), blockHash(CHARLIE)), anchors.anchorAt(1))
    }

    @Test
    fun theFirstParagraphHasNoPreviousNeighbourAndTheLastNoNextOne() {
        val anchors = chapter(ALPHA, BRAVO, CHARLIE)

        assertEquals(AnchorTrio(blockHash(ALPHA), null, blockHash(BRAVO)), anchors.anchorAt(0))
        assertEquals(AnchorTrio(blockHash(CHARLIE), blockHash(BRAVO), null), anchors.anchorAt(2))
    }

    @Test
    fun theHashesAndRangesOfEveryChapterOfTheGoldenVectorsAreTheServerOnes() {
        val chapters = AnchorVectors.read().chapters

        assertTrue(chapters.isNotEmpty())
        chapters.forEach { chapter ->
            val anchors = ChapterAnchors(chapter.content)
            val ranges = chapter.ranges.map { anchors.rangeHashOf(it.first, it.last) }

            assertEquals(chapter.name, chapter.hashes, anchors.hashes)
            assertEquals(chapter.name, chapter.ranges.map { it.hash }, ranges)
        }
    }

    @Test
    fun aParagraphStillAtItsStoredIndexIsFoundThere() {
        val anchors = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO)

        assertEquals(AnchorResolution.Exact(2), anchors.resolve(2, anchors.anchorAt(2)))
    }

    @Test
    fun aParagraphMovedByParagraphsAddedBeforeItIsFoundWhereItIsNow() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)
        val moved = chapter("Foreword.", "Map.", ALPHA, BRAVO, CHARLIE, DELTA, ECHO)

        assertEquals(AnchorResolution.Exact(4), moved.resolve(2, anchor))
    }

    @Test
    fun aParagraphFarFromItsStoredIndexIsFoundAnywhereInTheChapter() {
        val anchors = ChapterAnchors((0 until 20).joinToString("\n") { "Paragraph $it." })

        assertEquals(AnchorResolution.Exact(18), anchors.resolve(0, anchors.anchorAt(18)))
    }

    @Test
    fun identicalParagraphsEquallyFramedResolveNearestTheStoredIndexTheEarlierFirst() {
        val anchors = chapter(ALPHA, SEPARATOR, BRAVO, SEPARATOR, CHARLIE)
        val anchor = AnchorTrio(blockHash(SEPARATOR), blockHash("Gone."), blockHash("Lost."))

        assertEquals(AnchorResolution.Exact(1), anchors.resolve(2, anchor))
    }

    @Test
    fun beyondTheNeighbourhoodTheFirstIdenticalParagraphOfTheChapterWinsAsOnTheServer() {
        val paragraphs = (0 until 24).map { if (it == 8 || it == 14) SEPARATOR else "Paragraph $it." }
        val anchor = AnchorTrio(blockHash(SEPARATOR), blockHash("Gone."), blockHash("Lost."))

        assertEquals(AnchorResolution.Exact(8), chapter(*paragraphs.toTypedArray()).resolve(20, anchor))
    }

    @Test
    fun identicalParagraphsAreToldApartByTheirNeighbours() {
        val anchor = chapter(SEPARATOR, ALPHA, SEPARATOR, BRAVO, SEPARATOR, CHARLIE).anchorAt(4)
        val edited = chapter("Foreword.", "Map.", "Cast.", SEPARATOR, ALPHA, SEPARATOR, BRAVO, SEPARATOR, CHARLIE)

        assertEquals(AnchorResolution.Exact(7), edited.resolve(4, anchor))
    }

    @Test
    fun anEditedParagraphIsFoundBetweenItsTwoNeighbours() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)
        val edited = chapter("Foreword.", ALPHA, BRAVO, "Charlie, edited.", DELTA, ECHO)

        assertEquals(AnchorResolution.Edited(3), edited.resolve(2, anchor))
    }

    @Test
    fun theEdgeOfTheChapterFramesAnEditedFirstOrLastParagraph() {
        val original = chapter(ALPHA, BRAVO, CHARLIE)
        val firstEdited = chapter("Alpha, edited.", BRAVO, CHARLIE)
        val lastEdited = chapter(ALPHA, BRAVO, "Charlie, edited.")

        assertEquals(AnchorResolution.Edited(0), firstEdited.resolve(0, original.anchorAt(0)))
        assertEquals(AnchorResolution.Edited(2), lastEdited.resolve(2, original.anchorAt(2)))
    }

    @Test
    fun withOneNeighbourLeftTheParagraphBesideItIsALowConfidenceMatch() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)
        val edited = chapter(ALPHA, BRAVO, "Charlie, edited.", "Delta, edited.", ECHO)

        assertEquals(AnchorResolution.Approximate(2), edited.resolve(2, anchor))
    }

    @Test
    fun anEditedShortLineStaysBetweenItsNeighboursRatherThanOnAnIdenticalLineFarAway() {
        val paragraphs = (0 until 100).map { if (it == 50 || it == 90) HMM else "Paragraph $it." }
        val anchor = chapter(*paragraphs.toTypedArray()).anchorAt(50)
        val edited = paragraphs.toMutableList().apply { set(50, "Hmm...") }

        assertEquals(AnchorResolution.Edited(50), chapter(*edited.toTypedArray()).resolve(50, anchor))
    }

    @Test
    fun anIdenticalLineThatKeptNoNeighbourIsFoundNearItsIndexBeforeAGuess() {
        val anchor = chapter(ALPHA, BRAVO, HMM, DELTA, ECHO).anchorAt(2)
        val edited = chapter(ALPHA, BRAVO, "Note.", "Foxtrot.", HMM, "Delta, edited.", ECHO)

        assertEquals(AnchorResolution.Exact(4), edited.resolve(2, anchor))
    }

    @Test
    fun aRemovedParagraphBesideACommonLineFarAwayIsAnOrphanRatherThanAGuess() {
        val paragraphs = (0 until 100).map { if (it == 10 || it == 49 || it == 90) SCENE_BREAK else "Paragraph $it." }
        val anchor = chapter(*paragraphs.toTypedArray()).anchorAt(50)
        val removed = paragraphs.filterIndexed { index, _ -> index != 50 }

        assertEquals(AnchorResolution.Orphan, chapter(*removed.toTypedArray()).resolve(50, anchor))
    }

    @Test
    fun beyondTheNeighbourhoodAGuessStandsOnlyBesideTheOnlyCopyOfANeighbour() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)
        val foreword = (0 until 10).map { "Foreword $it." }
        val edited = foreword + listOf(ALPHA, BRAVO, "Charlie, edited.", "Delta, edited.", ECHO)

        assertEquals(AnchorResolution.Approximate(12), chapter(*edited.toTypedArray()).resolve(2, anchor))
    }

    @Test
    fun eachLineOfARunOfIdenticalLinesStaysWhereItWasWritten() {
        val run = ChapterAnchors(AnchorVectors.read().chapters.single { it.name == "run-of-identical-lines" }.content)

        assertEquals(AnchorResolution.Exact(1), run.resolve(1, run.anchorAt(1)))
        assertEquals(AnchorResolution.Exact(3), run.resolve(3, run.anchorAt(3)))
    }

    @Test
    fun aRemovedParagraphWhoseNeighboursNowTouchIsAnOrphan() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)

        assertEquals(AnchorResolution.Orphan, chapter(ALPHA, BRAVO, DELTA, ECHO).resolve(2, anchor))
    }

    @Test
    fun aRemovedLastParagraphIsAnOrphanRatherThanItsNeighbour() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE).anchorAt(2)

        assertEquals(AnchorResolution.Orphan, chapter(ALPHA, BRAVO).resolve(2, anchor))
    }

    @Test
    fun anAnchorWithNothingLeftInTheChapterIsAnOrphan() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE).anchorAt(1)

        assertEquals(AnchorResolution.Orphan, chapter(DELTA, ECHO, "Foxtrot.").resolve(1, anchor))
    }

    @Test
    fun anEmptyChapterHasNoParagraphAndEveryAnchorIsAnOrphanThere() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE).anchorAt(1)
        val blank = ChapterAnchors(" \n\u3000\n")

        assertEquals(emptyList<String>(), blank.hashes)
        assertEquals(AnchorResolution.Orphan, blank.resolve(1, anchor))
        assertEquals(AnchorResolution.Orphan, ChapterAnchors("").resolve(0, anchor))
    }

    @Test
    fun anAnchorWrittenBeforeNeighboursWereKeptLandsOnTheIdenticalParagraphNearestItsIndex() {
        val anchors = chapter(SEPARATOR, ALPHA, BRAVO, SEPARATOR, CHARLIE)
        val legacy = AnchorTrio(blockHash(SEPARATOR), previousHash = null, nextHash = null)

        assertEquals(AnchorResolution.Exact(3), anchors.resolve(3, legacy))
    }

    @Test
    fun aPassageOverSeveralParagraphsIsFoundWholeNearestItsStoredIndex() {
        val written = chapter(ALPHA, BRAVO, CHARLIE, DELTA)
        val anchor = StoredAnchor(1, blockHash(BRAVO), blockCount = 2, rangeHash = written.rangeHashOf(1, 2))
        val moved = chapter("Foreword.", BRAVO, ALPHA, BRAVO, CHARLIE, DELTA)

        assertEquals(AnchorResolution.Exact(1), written.locate(anchor))
        assertEquals(AnchorResolution.Exact(3), moved.locate(anchor))
    }

    @Test
    fun aPassageOverSeveralParagraphsWithOneOfThemEditedIsAnOrphan() {
        val written = chapter(ALPHA, BRAVO, CHARLIE, DELTA)
        val anchor = StoredAnchor(1, blockHash(BRAVO), blockCount = 2, rangeHash = written.rangeHashOf(1, 2))

        assertEquals(AnchorResolution.Orphan, chapter(ALPHA, BRAVO, "Charlie, edited.", DELTA).locate(anchor))
    }

    @Test
    fun aPassageOfOneParagraphIsLocatedAsItResolves() {
        val anchor = chapter(ALPHA, BRAVO, CHARLIE, DELTA, ECHO).anchorAt(2)
        val stored = StoredAnchor(2, anchor.textHash, anchor.previousHash, anchor.nextHash)
        val edited = chapter("Foreword.", ALPHA, BRAVO, "Charlie, edited.", DELTA, ECHO)

        assertEquals(AnchorResolution.Edited(3), edited.locate(stored))
    }

    @Test
    fun theExcerptOfAShortParagraphIsTheParagraphWithoutItsSurroundingSpaces() {
        assertEquals("Alpha.", excerptOf("\u3000 Alpha. "))
        assertEquals("Bravo.", chapter(ALPHA, " Bravo.").excerptAt(1))
    }

    @Test
    fun theExcerptOfALongParagraphIsCutWithAnEllipsisWithinTheLimit() {
        val excerpt = excerptOf("a".repeat(MAX_EXCERPT_LENGTH + 1))

        assertEquals(MAX_EXCERPT_LENGTH, excerpt.length)
        assertEquals("a".repeat(MAX_EXCERPT_LENGTH - 1) + "…", excerpt)
    }

    @Test
    fun theExcerptNeverCutsACharacterInTwo() {
        val excerpt = excerptOf("a".repeat(MAX_EXCERPT_LENGTH - 2) + "\uD83D\uDD25".repeat(2))

        assertEquals("a".repeat(MAX_EXCERPT_LENGTH - 2) + "…", excerpt)
    }

    private fun chapter(vararg paragraphs: String): ChapterAnchors = ChapterAnchors(paragraphs.joinToString("\n"))

    private companion object {
        const val ALPHA = "Alpha."
        const val BRAVO = "Bravo."
        const val CHARLIE = "Charlie."
        const val DELTA = "Delta."
        const val ECHO = "Echo."
        const val SEPARATOR = "***"
        const val HMM = "Hmm."
        const val SCENE_BREAK = "* * *"
    }
}
