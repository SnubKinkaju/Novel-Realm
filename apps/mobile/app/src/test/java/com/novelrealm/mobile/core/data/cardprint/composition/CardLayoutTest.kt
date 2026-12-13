package com.novelrealm.mobile.core.data.cardprint.composition

import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.LineBreakMeasurer
import java.awt.font.TextAttribute
import java.io.File
import java.text.AttributedString
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardLayoutTest {
    private val catalogue = CardCatalogue.read(catalogueAsset().readText())
    private val template = catalogue.template(CardTemplateId.VOILE)
    private val frame = CardComposition(catalogue, template, catalogue.defaultFormat,
        CardType.of(template, CardLook(CardTemplateId.VOILE)))
    private val font = Font.createFont(
        Font.TRUETYPE_FONT,
        File(catalogueAsset().parentFile, "fonts/spectral/Spectral-Medium.ttf"),
    )

    private val metrics = FontRenderContext(null, true, true)
    private val source = CardPassage("", 7, "Les Marées d’Ardent", null, 1, "Le départ")

    @Test
    fun fitsThirtyTwoHundredFiftyAndFiveHundredUnitsWithoutClippingTheCredit() {
        for (length in listOf(30, 250, 500)) {
            val text = "La mer monte sur la jetée. ".repeat(20).take(length)
            val plan = fit(text)
            val last = plan.blocks.last()

            assertEquals(length, plan.blocks.first().run.text.length)
            assertTrue(plan.fits)
            assertTrue(last.top + last.measure.height <= frame.column.bottom)
            assertTrue(plan.blocks.first().top >= frame.column.top)
        }
    }

    @Test
    fun aChangeOfFormatRecomposesTheWindowAndKeepsTheWholeSource() {
        val window = catalogue.template(CardTemplateId.FENETRE)
        val type = CardType.of(window, CardLook(CardTemplateId.FENETRE))
        val dimensions = listOf(1080 to 1350, 1080 to 1920, 1080 to 1080, 1920 to 1080)
        val formats = listOf("portrait", "story", "square", "landscape")
        formats.zip(dimensions).forEach { (format, size) ->
            val composition = CardComposition(catalogue, window, format, type)
            val plan = CardLayout(composition,
                ::measure).fit(CardWords("La mer.", source.novel, "Chapter 1", wordmark = "Novel Realm"))

            assertEquals(size, composition.format.width to composition.format.height)
            assertTrue(plan.fits)
            assertTrue(plan.blocks.last().top + plan.blocks.last().measure.height <= composition.column.bottom)
            assertEquals(format == "landscape", composition.panel.left > 0)
        }
    }

    @Test
    fun refusesFiveHundredAndOneUnitsEvenWhenTheyFit() {
        assertFalse(fit("i".repeat(501)).fits)
    }

    @Test
    fun preservesThePassageAcrossParagraphsScriptsAndGraphemeClusters() {
        val french = "« La mer ! » e\u0301 👩🏽‍🚀"
        val text = listOf(french, "في البحر 2026", "静かな海を渡る。").joinToString("\n\n")
        val plan = fit(text)

        assertTrue(plan.fits)
        assertEquals(text, plan.blocks.first().run.text)
        assertTrue(plan.blocks.first().measure.lines >= 5)
    }

    @Test
    fun measuresTheWholeLongTitleBeforeShrinkingTheBody() {
        val title = "Les longues nuits des gardiens du dernier phare ".repeat(4).trim()
        val words = CardWords("Au matin.", title, "Chapter 1", wordmark = "Novel Realm")
        val plan = CardLayout(frame, ::measure).fit(words)
        val (body, credit, chapter) = plan.blocks

        assertTrue(plan.fits)
        assertTrue(credit.measure.lines > 1)
        assertTrue(credit.top >= body.top + body.measure.height)
        assertTrue(chapter.top >= credit.top + credit.measure.height)
        assertEquals(title, credit.run.text)
        assertTrue(chapter.run.text.endsWith(words.wordmark))
    }

    @Test
    fun anExceptionalNumberOfParagraphsRequiresAnExplicitChoice() {
        assertFalse(fit("Eau\n\n".repeat(70)).fits)
    }

    @Test
    fun aTextTooLongForTheRoomIsClippedToItAndReportedAsNotFitting() {
        val plan = fit("Eau\n\n".repeat(90))

        assertFalse(plan.fits)
        assertTrue(plan.blocks.first().clipped)
        assertTrue(plan.blocks.last().top + plan.blocks.last().measure.height <= frame.column.bottom)
    }

    private fun fit(body: String): CardPlan =
        CardLayout(frame, ::measure).fit(CardWords(body, source.novel, "Chapter 1", wordmark = "Novel Realm"))

    private fun measure(run: CardRun): CardMeasure {
        val actual = font.deriveFont(run.size.toFloat())
        val lines = run.text.split('\n').sumOf { paragraph ->
            val attributed = AttributedString(paragraph.ifEmpty { " " })
            attributed.addAttribute(TextAttribute.FONT, actual)

            val iterator = attributed.iterator
            val measurer = LineBreakMeasurer(iterator, metrics)
            var count = 0

            while (measurer.position < iterator.endIndex) {
                measurer.nextLayout(frame.column.width.toFloat())
                count++
            }

            count
        }

        return CardMeasure(ceil(lines * run.size * run.leading).toInt(), lines)
    }
}
