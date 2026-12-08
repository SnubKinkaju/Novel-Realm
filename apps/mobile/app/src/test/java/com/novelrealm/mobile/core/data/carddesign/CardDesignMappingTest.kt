package com.novelrealm.mobile.core.data.carddesign

import com.novelrealm.mobile.core.data.quotecard.CardAlign
import com.novelrealm.mobile.core.data.quotecard.CardFamily
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardPicture
import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardSignature
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.novelrealm.client.model.CardTemplate as WireTemplate

class CardDesignMappingTest {
    private val card = QuoteCard(
        look = CardLook(CardTemplateId.FENETRE, CardTint.AUTO, CardFamily.entries.first(), true,
            CardAlign.entries.first()),
        ratio = CardRatio.STORY,
        picture = CardPicture(PictureSource.COVER, focusX = 0.25f, focusY = 0.75f, zoom = 1.5f),
        signature = CardSignature(chapterTitle = true, author = true),
        kept = CardRange(2, 40),
        rewrite = "Un passage réécrit",
        marks = listOf(CardRange(0, 2), CardRange(5, 9)),
        layout = mapOf(CardLayer.TITLE to LayerPlacement(0.5f, 0.1f, 1.2f, null)),
    )

    @Test
    fun aCardComesBackFromTheServerAsItLeft() {
        assertEquals(card, card.toDesign().toCard())
    }

    @Test
    fun theIdOfAPhotoStaysOnThisDevice() {
        val onPhoto = card.copy(picture = CardPicture(PictureSource.PHOTO, photo = "photo-1"))

        assertEquals(onPhoto.copy(picture = CardPicture(PictureSource.PHOTO)), onPhoto.toDesign().toCard())
    }

    @Test
    fun aValueThisAppDoesNotKnowLeavesTheDefaultCard() {
        val design = card.toDesign()
        val unknown = design.copy(look = design.look.copy(template = WireTemplate.UNKNOWN_DEFAULT_OPEN_API))

        assertNull(unknown.toCard())
    }

    @Test
    fun valuesBeyondTheLimitsOfTheServerAreHeldWithinThem() {
        val design = card.copy(picture = CardPicture(zoom = 2.4f, focusX = 1.0001f)).toDesign()

        assertEquals(1.8f, design.picture.zoom)
        assertEquals(1f, design.picture.focusX)
    }
}
