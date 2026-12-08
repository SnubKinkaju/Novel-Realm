package com.novelrealm.mobile.core.data.cardprint.thumbnail

import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Test

private val LAST = CardLook(CardTemplateId.PAGE, CardTint.NIGHT)

class QuoteThumbnailsTest {
    @Test
    fun theCardTheOwnerDesignedWinsOverTheirLastLook() {
        val designed = QuoteCard(CardLook(CardTemplateId.LUEUR), CardRatio.STORY, rewrite = "Texte retouché")

        assertEquals(designed, thumbnailCard(designed, LAST))
    }

    @Test
    fun withoutADesignedCardTheLastLookThenVoileApply() {
        assertEquals(QuoteCard(LAST), thumbnailCard(null, LAST))
        assertEquals(QuoteCard(CardLook(CardTemplateId.VOILE)), thumbnailCard(null, null))
    }
}
