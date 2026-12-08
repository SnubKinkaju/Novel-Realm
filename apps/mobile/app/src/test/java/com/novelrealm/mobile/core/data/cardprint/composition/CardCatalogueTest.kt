package com.novelrealm.mobile.core.data.cardprint.composition

import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun catalogueAsset() = File("src/main/assets", CardCatalogue.ASSET)

class CardCatalogueTest {
    private val catalogue = CardCatalogue.read(catalogueAsset().readText())

    @Test
    fun readsTheFiveTemplatesOfTheSecondSchemaInTheirOrder() {
        assertEquals(CardTemplateId.entries.map { it.key }, catalogue.templates.map { it.id })
        assertEquals("voile", catalogue.defaultTemplate)
        assertEquals(CardTemplateId.PAGE, CardTemplateId.entries.first { it.key == catalogue.fallbackTemplate })
    }

    @Test
    fun everyTemplateHasALayoutForEveryRatioAndTheWideBand() {
        val keys = CardRatio.entries.map { it.key } + "landscape"

        catalogue.templates.forEach { template ->
            assertTrue(template.id, keys.all { it in template.layouts && it in catalogue.formats })
        }
    }

    @Test
    fun onlyTheTemplatesWithAPictureFrameOne() {
        val framed = catalogue.templates.filter { it.hasPicture }.map { it.id }

        assertEquals(listOf("voile", "fenetre", "contrejour"), framed)
    }
}
