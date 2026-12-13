package com.novelrealm.mobile.core.data.cardprint.drafting

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.core.graphics.get
import androidx.core.graphics.toColorInt
import com.novelrealm.mobile.core.data.cardprint.artwork.CoverPalette
import com.novelrealm.mobile.core.data.cardprint.artwork.coverPalette
import com.novelrealm.mobile.core.data.cardprint.composition.CardCatalogue
import com.novelrealm.mobile.core.data.cardprint.composition.CardWording
import com.novelrealm.mobile.core.data.cardprint.printing.CardFit
import com.novelrealm.mobile.core.data.cardprint.printing.CardFonts
import com.novelrealm.mobile.core.data.cardprint.printing.CardPrinter
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.data.cardprint.printing.SceneBuilder
import com.novelrealm.mobile.core.data.cardprint.printing.SceneInput
import com.novelrealm.mobile.core.data.cardprint.printing.ScenePictures
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.QuoteCard

/** A scene and the look it was built for. */
internal data class SceneEntry(val look: CardLook, val scene: CardScene)

/** The scene of the card and the scenes of its neighbours in the template pager, ready before a swipe reaches them. */
internal data class StageScenes(val current: SceneEntry? = null, val neighbours: List<SceneEntry> = emptyList()) {
    fun of(look: CardLook): CardScene? = (listOfNotNull(current) + neighbours).firstOrNull { it.look == look }?.scene
}

/**
 * What the stage shows: the card, the looks of the pager in order and the [index] of the card among them, and whether
 * the whole passage is laid out.
 */
internal data class StageRequest(val card: QuoteCard, val looks: List<CardLook>, val index: Int, val whole: Boolean,
    val page: Int)

/** The card's words that do not change while it is edited: the passage and the reader's pseudo. */
internal data class SceneText(val passage: CardPassage, val pseudo: String?)

/**
 * The scenes of one forge: the catalogue, the fonts and the pictures, and every scene, fit and print made from them.
 * Its functions block: the ViewModel calls them on the worker.
 */
internal class SceneSet(resources: Resources) {
    val wording = CardWording(resources)
    val catalogue = CardCatalogue.open(resources.assets)
    private val builder = SceneBuilder(catalogue, CardFonts(resources.assets), wording)
    private val printer = CardPrinter()

    @Volatile
    var pictures = ScenePictures(palette = fallbackPalette())
        private set

    fun stage(request: StageRequest, text: SceneText): StageScenes {
        val card = request.card
        val current = SceneEntry(card.look, scene(card, text, request))

        if (request.whole) return StageScenes(current)

        val index = request.index
        val neighbours = listOfNotNull(request.looks.getOrNull(index - 1), request.looks.getOrNull(index + 1))
            .filter { it != card.look }
            .map { look -> SceneEntry(look, scene(card.copy(look = look), text, request.copy(page = 0))) }

        return StageScenes(current, neighbours)
    }

    fun fit(card: QuoteCard, passage: CardPassage, ratio: CardRatio): CardFit = builder.fit(card, passage, ratio)

    fun fits(card: QuoteCard, passage: CardPassage, ratio: CardRatio): Boolean =
        fit(card, passage, ratio) == CardFit.Fits

    /** Every page of the card at its full size, as the exports send it. */
    fun pages(card: QuoteCard, text: SceneText): List<Bitmap> {
        val first = build(card, text, 0)

        return (0 until first.pages).map { page -> printer.print(if (page == 0) first else build(card, text, page)) }
    }

    fun print(card: QuoteCard, text: SceneText, width: Int, format: String? = null): Bitmap =
        printer.print(builder.build(SceneInput(card, text.passage, text.pseudo, pictures, format = format)), width)

    /** Takes the cover, or a new photo, and samples the palette of the cover. */
    fun show(cover: Bitmap?, photo: Bitmap?) {
        val palette = if (cover === pictures.cover) pictures.palette else cover?.let(::sample) ?: fallbackPalette()
        pictures = ScenePictures(cover, photo, palette)
    }

    private fun scene(card: QuoteCard, text: SceneText, request: StageRequest): CardScene =
        builder.build(SceneInput(card, text.passage, text.pseudo, pictures, request.whole, request.page))

    fun build(card: QuoteCard, text: SceneText, page: Int): CardScene =
        builder.build(SceneInput(card, text.passage, text.pseudo, pictures, page = page))

    private fun sample(image: Bitmap): CoverPalette {
        val grid = catalogue.palette.grid
        val pixels = IntArray(grid * grid) { i ->
            val x = ((i % grid + HALF) * image.width / grid).toInt()
            val y = ((i / grid + HALF) * image.height / grid).toInt()

            image[x, y]
        }

        return coverPalette(pixels, catalogue.palette, fallbackPalette(), catalogue.colors.ivory.toColorInt())
    }

    private fun fallbackPalette() = CoverPalette(listOf(catalogue.colors.ink.toColorInt(),
        catalogue.colors.accent.toColorInt()))

    companion object {
        private const val HALF = 0.5

        /** The looks of the pager: the five templates in the catalogue's order, then the saved looks. */
        fun looks(current: CardLook, saved: List<CardLook>): List<CardLook> =
            CardTemplateId.entries.map { templateLook(current, it) } + saved

        /** The page of the pager the card stands on: a plain template look, else a saved look, else its template. */
        fun indexOf(current: CardLook, saved: List<CardLook>): Int = when {
            templateLook(current, current.template) == current -> current.template.ordinal
            current in saved -> CardTemplateId.entries.size + saved.indexOf(current)
            else -> current.template.ordinal
        }
    }
}
