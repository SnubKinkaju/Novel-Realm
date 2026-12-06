package com.novelrealm.mobile.core.data.cardprint.composition

import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.CardSignature
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ORIGINAL = "La mer monte. Le phare s’allume."

class CardWordsTest {
    private val passage = CardPassage(ORIGINAL, 7, "Les Marées d’Ardent", null, 1, "Le départ", "Iris Vey")
    private val card = QuoteCard(CardLook(CardTemplateId.VOILE))

    @Test
    fun anExcerptCutInsideASentenceIsMarkedWithEllipses() {
        assertEquals("[…] mer monte […]", CardWords.of(passage, card.copy(kept = CardRange(3, 12)), null).body)
        assertEquals("Le phare s’allume.", CardWords.of(passage, card.copy(kept = CardRange(14, 32)), null).body)
    }

    @Test
    fun aRewriteThatIsNotInThePassageIsCreditedAfterTheNovel() {
        val adapted = CardWords.of(passage, card.copy(rewrite = "La mer se lève."), null)

        assertEquals("D’après Les Marées d’Ardent", adapted.title)
        assertEquals("Les Marées d’Ardent", CardWords.of(passage, card.copy(rewrite = "Le phare"), null).title)
    }

    @Test
    fun theSignatureAddsTheChapterTitleTheAuthorAndTheReader() {
        val signed = card.copy(signature = CardSignature(chapterTitle = true, author = true, reader = true))

        assertEquals("Chapitre 1", CardWords.of(passage, card, "Lou").details)
        assertEquals("Chapitre 1 · Le départ\nIris Vey\nChoisi par Lou", CardWords.of(passage, signed, "Lou").details)
        assertEquals(
            "Chapitre 1 — Le départ",
            CardWords.of(passage.copy(chapterTitle = "Chapitre 1 — Le départ"), signed, null).details.lines().first(),
        )

        assertEquals(
            "Chapter 1 - 1: Nightmare Begins",
            CardWords.of(passage.copy(chapterTitle = "Chapter 1 - 1: Nightmare Begins"), signed, null).details.lines()
                .first(),
        )

        assertEquals("Chapitre 1", CardWords.of(passage.copy(chapterTitle = ""), signed, null).details.lines().first())
    }

    @Test
    fun theWholePassageShowsTheWordsLeftOutFaint() {
        val words = CardWords.of(passage, card.copy(kept = CardRange(14, 32)), null, whole = true)

        assertEquals(ORIGINAL, words.body)
        assertEquals(listOf(0 until 14), words.ghosts)
    }

    @Test
    fun anEmptyRewriteShowsThePlaceholderAndAPageCountsItself() {
        val empty = CardWords.of(passage, card.copy(rewrite = ""), null)

        assertTrue(empty.placeholder)
        assertEquals("Chapitre 1\nCarte 2 / 3", CardWords("abc", "t", "Chapitre 1").page(1..2, 1, 3).details)
    }
}
