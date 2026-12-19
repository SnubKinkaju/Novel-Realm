package com.novelrealm.mobile.core.data.cardprint.thumbnail

import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val LAST = CardLook(CardTemplateId.PAGE, CardTint.NIGHT)

class QuoteThumbnailsTest {
    @Test
    fun anUnsignedRequestCannotReuseTheFormerReadersSignature() {
        val passage = CardPassage("Sample", 1, "Novel", null, 3, "Opening")
        val signed = ThumbnailRequest(passage, 400, "Iris")
        val design = QuoteCard(LAST)
        val cache = mapOf(ThumbnailKey("fr", design, signed) to "signed print")

        assertEquals("signed print", cache[ThumbnailKey("fr", design, signed.copy())])
        assertNull(cache[ThumbnailKey("fr", design, signed.copy(signature = null))])
    }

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
