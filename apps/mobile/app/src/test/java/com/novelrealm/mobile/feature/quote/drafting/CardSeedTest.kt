package com.novelrealm.mobile.feature.quote.drafting

import com.novelrealm.mobile.core.data.quotecard.CardArchive
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Test

private val RESTORED = QuoteCard(CardLook(CardTemplateId.PAGE))
private val BY_QUOTE = QuoteCard(CardLook(CardTemplateId.LUEUR))
private val BY_PASSAGE = QuoteCard(CardLook(CardTemplateId.FENETRE))
private val LAST = CardLook(CardTemplateId.CONTREJOUR)

class CardSeedTest {
    private val archive = CardArchive(lastLook = LAST, lastRatio = CardRatio.SQUARE)
    private val fitsEverywhere = { _: QuoteCard, _: CardRatio -> true }

    @Test
    fun theRestoredCardThenTheQuoteThenThePassageWin() {
        assertEquals(RESTORED, CardSeed.seed(SeedSources(RESTORED, BY_QUOTE, BY_PASSAGE, archive), fitsEverywhere))
        assertEquals(BY_QUOTE, CardSeed.seed(SeedSources(null, BY_QUOTE, BY_PASSAGE, archive), fitsEverywhere))
        assertEquals(BY_PASSAGE, CardSeed.seed(SeedSources(null, null, BY_PASSAGE, archive), fitsEverywhere))
    }

    @Test
    fun theServerCardOpensOnlyWhenThisDeviceHasNone() {
        val server = QuoteCard(CardLook(CardTemplateId.FENETRE), CardRatio.STORY)

        assertEquals(server, CardSeed.seed(SeedSources(null, null, null, archive, server), fitsEverywhere))
        assertEquals(BY_QUOTE, CardSeed.seed(SeedSources(null, BY_QUOTE, null, archive, server), fitsEverywhere))
    }

    @Test
    fun aNewCardStartsFromTheLastLookAndRatioElseFromVoile() {
        assertEquals(QuoteCard(LAST, CardRatio.SQUARE), CardSeed.seed(SeedSources(null, null, null, archive),
            fitsEverywhere))
        assertEquals(QuoteCard(CardLook(CardTemplateId.VOILE)), CardSeed.seed(SeedSources(null, null, null,
            CardArchive()), fitsEverywhere))
    }

    @Test
    fun aNewCardWhoseTextFitsOnlyInTheStoryOpensThere() {
        val storyOnly = { _: QuoteCard, ratio: CardRatio -> ratio == CardRatio.STORY }

        assertEquals(CardRatio.STORY, CardSeed.seed(SeedSources(null, null, null, archive), storyOnly).ratio)
    }
}
