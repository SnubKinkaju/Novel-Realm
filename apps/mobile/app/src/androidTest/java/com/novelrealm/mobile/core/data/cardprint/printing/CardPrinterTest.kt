package com.novelrealm.mobile.core.data.cardprint.printing

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.core.data.cardprint.composition.CardCatalogue
import com.novelrealm.mobile.core.data.cardprint.composition.CardWording
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.CardTint
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardPrinterTest {
    private val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
    private val builder = SceneBuilder(CardCatalogue.open(assets), CardFonts(assets),
        CardWording(InstrumentationRegistry.getInstrumentation().targetContext.resources))
    private val printer = CardPrinter()
    private val card = QuoteCard(CardLook(CardTemplateId.VOILE))
    private val passage = passage(
        """
            « La mer ! »

            في البحر 2026 👩🏽‍🚀

            静かな海を渡る。
        """.trimIndent(),
        "Les Marées d’Ardent",
    )

    @Test
    fun rendersOpaquePortraitsForTenDifferentCovers() {
        val samples = listOf(
            null,
            Color.WHITE,
            Color.BLACK,
            Color.GRAY,
            Color.YELLOW,
            Color.BLUE,
            Color.RED,
            Color.GREEN,
            Color.CYAN,
            Color.MAGENTA,
        )

        for ((index, color) in samples.withIndex()) {
            val cover = color?.let { sampleCover(index, it) }
            val scene = builder.build(SceneInput(card, passage, null, ScenePictures(cover = cover)))

            val bitmap = printer.print(scene)

            assertEquals(1080, bitmap.width)
            assertEquals(1350, bitmap.height)
            assertEquals(255, Color.alpha(bitmap.getPixel(0, 0)))
            assertEquals(CardFit.Fits, scene.fit)
            bitmap.recycle()
        }
    }

    private fun sampleCover(index: Int, color: Int): Bitmap {
        val side = if (index == 1) 1 else 64
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)

        if (index > 5) bitmap.setPixels(IntArray(side) { Color.WHITE }, 0, side, 0, side / 2, side, 1)

        return bitmap
    }

    @Test
    fun everyTemplateAndTintPrintsDeterministically() {
        val cover = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(93, 52, 124)) }

        for (template in CardTemplateId.entries) {
            for (tint in CardTint.entries) {
                val input = SceneInput(QuoteCard(CardLook(template, tint)), passage, "Lecteur", ScenePictures(cover))
                val first = printer.print(builder.build(input), 96)
                val second = printer.print(builder.build(input), 96)

                assertTrue(first.sameAs(second))
                first.recycle()
                second.recycle()
            }
        }
    }

    @Test
    fun realFontMeasurementKeepsAllFiveHundredUnitsOnOneStoryCard() {
        val title = "Les longues nuits des gardiens du dernier phare ".repeat(3)
        val story = card.copy(ratio = CardRatio.STORY)

        for (length in listOf(30, 250, 500)) {
            val body = "La mer monte sur la jetée. ".repeat(20).take(length)
            val scene = builder.build(SceneInput(story, passage(body, title), null, ScenePictures()))

            assertEquals(body, scene.setting.words.body)
            assertEquals(CardFit.Fits, scene.fit)
            assertEquals(1920, scene.height)
        }
    }

    private fun passage(text: String, novel: String) = CardPassage(text, 1, novel, null, 1, "")
}
