package com.novelrealm.mobile.core.data.cardprint.drafting

import com.novelrealm.mobile.core.data.quotecard.CardFamily
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val ORIGINAL = "La mer monte. Le phare s’allume."

class CardEditTest {
    private val card = QuoteCard(CardLook(CardTemplateId.VOILE, CardTint.NIGHT, family = CardFamily.SANS))

    @Test
    fun aTemplateTakesTheTintAndNoneOfTheTypeOverrides() {
        val look = templateLook(card.look, CardTemplateId.PAGE)

        assertEquals(CardLook(CardTemplateId.PAGE, CardTint.NIGHT), look)
        assertEquals(look, card.apply(CardEdit.Look(look), ORIGINAL).look)
    }

    @Test
    fun trimmingToTheWholePassageKeepsNoRangeAndClipsTheMarks() {
        val marked = card.copy(marks = listOf(CardRange(3, 6), CardRange(17, 22)))

        assertNull(marked.apply(CardEdit.Trim(CardRange(0, ORIGINAL.length)), ORIGINAL).kept)
        assertEquals(listOf(CardRange(3, 6)), marked.apply(CardEdit.Trim(CardRange(0, 13)), ORIGINAL).marks)
    }

    @Test
    fun theOriginalClearsTheRangeTheRewriteAndTheMarks() {
        val edited = card.copy(kept = CardRange(0, 13), rewrite = "La mer.", marks = listOf(CardRange(3, 6)))

        assertEquals(card, edited.apply(CardEdit.Original, ORIGINAL))
    }

    @Test
    fun aRewriteEqualToTheExcerptOrEmptyGivesTheOriginalBack() {
        val kept = card.copy(kept = CardRange(0, 13))

        assertNull(kept.copy(rewrite = " La mer monte. ").settledRewrite(ORIGINAL).rewrite)
        assertNull(kept.copy(rewrite = "").settledRewrite(ORIGINAL).rewrite)
        assertEquals("La mer.", kept.copy(rewrite = "La mer.").settledRewrite(ORIGINAL).rewrite)
    }

    @Test
    fun aRewriteIsCutAtFiveHundredUnitsAndDropsTheMarks() {
        val rewritten = card.copy(marks = listOf(CardRange(3, 6))).apply(CardEdit.Rewrite("a".repeat(600)), ORIGINAL)

        assertEquals(QuoteCard.MAX_LENGTH, rewritten.rewrite?.length)
        assertEquals(emptyList<CardRange>(), rewritten.marks)
    }
}
