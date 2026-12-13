package com.novelrealm.mobile.core.data.cardprint.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import com.novelrealm.mobile.core.data.cardprint.arrangement.LayerBox
import com.novelrealm.mobile.core.data.cardprint.arrangement.SceneLayer
import com.novelrealm.mobile.core.data.cardprint.arrangement.SceneLayers
import com.novelrealm.mobile.core.data.cardprint.artwork.BackdropCache
import com.novelrealm.mobile.core.data.cardprint.artwork.BackdropTone
import com.novelrealm.mobile.core.data.cardprint.artwork.BlurArea
import com.novelrealm.mobile.core.data.cardprint.artwork.CardFraming
import com.novelrealm.mobile.core.data.cardprint.artwork.CoverBackdrop
import com.novelrealm.mobile.core.data.cardprint.artwork.CoverPalette
import com.novelrealm.mobile.core.data.cardprint.artwork.pictureArea
import com.novelrealm.mobile.core.data.cardprint.composition.CardCatalogue
import com.novelrealm.mobile.core.data.cardprint.composition.CardComposition
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast
import com.novelrealm.mobile.core.data.cardprint.composition.CardPlan
import com.novelrealm.mobile.core.data.cardprint.composition.CardType
import com.novelrealm.mobile.core.data.cardprint.composition.CardWording
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.CardPicture
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.PictureSource
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import kotlin.math.roundToInt

private const val SAMPLE_WIDTH = 270f

/** The cover and the photo a card may show, and the main colours of its cover. */
internal data class ScenePictures(val cover: Bitmap? = null, val photo: Bitmap? = null,
    val palette: CoverPalette = CoverPalette(Color.DKGRAY, Color.GRAY))

/**
 * What a scene is built from. [whole] lays out the whole passage, as the text tool shows it; [format] replaces the
 * format of the ratio, for the wide bands the app draws.
 */
internal data class SceneInput(
    val card: QuoteCard,
    val passage: CardPassage,
    val pseudo: String?,
    val pictures: ScenePictures,
    val whole: Boolean = false,
    val page: Int = 0,
    val format: String? = null,
)

/** The veil laid behind the letters until they read at the contrast the catalogue asks for. */
internal class ContrastBand(val area: RectF, val paint: Paint)

/** The contrast band behind the letters, and the fade at the foot of a body cut short. */
internal class SceneEffects(val band: ContrastBand?, val fade: Paint?)

/**
 * The text blocks of a scene where the card's layout puts them, the [safe] area they stay in, and the rows of a
 * story the app showing it leaves uncovered, [story], null on the other formats.
 */
internal data class SceneArrangement(val layers: List<SceneLayer>, val safe: LayerBox, val story: LayerBox? = null)

/**
 * A card ready to draw, immutable: the backdrop with its colours and picture, the letters laid out, fitted and placed,
 * the contrast band. The stage draws it every frame and the export prints it, through the same [CardPainter].
 */
internal class CardScene(
    val backdrop: CoverBackdrop,
    val setting: CardSetting,
    val framing: CardFraming,
    val arrangement: SceneArrangement,
    val effects: SceneEffects,
) {
    val band: ContrastBand? get() = effects.band
    val fade: Paint? get() = effects.fade
    val layers: List<SceneLayer> get() = arrangement.layers

    fun layer(kind: CardLayer): SceneLayer? = layers.firstOrNull { it.layer == kind }

    val frame: CardComposition get() = backdrop.frame
    val width: Int get() = frame.format.width
    val height: Int get() = frame.format.height
    val fit: CardFit get() = setting.fit
    val pages: Int get() = (fit as? CardFit.Paged)?.count ?: 1
    val plan: CardPlan get() = setting.plan
    val body = RectF(frame.column.left.toFloat(), plan.body.top.toFloat(), frame.column.right.toFloat(),
        plan.body.bottom.toFloat())
    val credits = RectF(frame.column.left.toFloat(), plan.title.top.toFloat(), frame.column.right.toFloat(),
        plan.blocks.last().bottom.toFloat())
}

/** Builds the scenes of the cards off the main thread, keeping the typesetting and the blurred pictures in memory. */
internal class SceneBuilder(val catalogue: CardCatalogue, fonts: CardFonts, private val wording: CardWording,
    private val backdrops: BackdropCache =
    BackdropCache()) {
    private val typesetter = CardTypesetter(fonts, wording)

    fun build(input: SceneInput): CardScene {
        val card = input.card
        val template = catalogue.template(card.look.template)
        val frame = CardComposition(catalogue, template, input.format ?: card.ratio.key,
            CardType.of(template, card.look))
        val palette = input.pictures.palette
        val tone = BackdropTone.of(template.tintRole, card.look.tint, palette, catalogue.colors)
        val backdrop = CoverBackdrop(frame, picture(frame, card.picture, input.pictures), palette, tone)
        val words = wording.words(input.passage, card, input.pseudo, input.whole)
        val setting = typesetter.set(frame, words, backdrop.ink, input.page)
        val framing = framing(frame, card.picture)
        val layers = SceneLayers(frame, setting)
        val arrangement = SceneArrangement(layers.place(if (input.whole) emptyMap() else card.layout), layers.safe,
            layers.story)
        val band = band(backdrop, lettered(setting.plan, arrangement.layers), framing)

        return CardScene(backdrop, setting, framing, arrangement, SceneEffects(band, fade(frame, setting.plan)))
    }

    /** How the text of [card] fits in [ratio], measured without drawing anything. */
    fun fit(card: QuoteCard, passage: CardPassage, ratio: CardRatio): CardFit {
        val template = catalogue.template(card.look.template)
        val frame = CardComposition(catalogue, template, ratio.key, CardType.of(template, card.look))

        return typesetter.set(frame, wording.words(passage, card, null), Color.BLACK, 0).fit
    }

    private fun picture(frame: CardComposition, picture: CardPicture, pictures: ScenePictures): Bitmap? {
        val area = pictureArea(frame) ?: return null
        val source = pictures.photo?.takeIf { picture.source == PictureSource.PHOTO } ?: pictures.cover

        return source?.let { backdrops.picture(it, BlurArea(frame.template.blur, area.width(), area.height())) }
    }

    private fun band(backdrop: CoverBackdrop, rows: IntRange, framing: CardFraming): ContrastBand? {
        val scale = SAMPLE_WIDTH / backdrop.width
        val sampleHeight = (backdrop.height * scale).roundToInt().coerceAtLeast(1)
        val sample = createBitmap(SAMPLE_WIDTH.roundToInt(), sampleHeight)
        Canvas(sample).apply { scale(scale, scale) }.also { backdrop.draw(it, framing) }

        val column = backdrop.frame.column
        val top = rows.first
        val bottom = rows.last
        val region = Rect((column.left * scale).toInt(), (top * scale).toInt(),
            (column.right * scale).roundToInt().coerceAtMost(sample.width),
            (bottom * scale).roundToInt().coerceAtMost(sample.height))
        val worst = extremeColor(sample, region, backdrop.light)
        sample.recycle()

        val opacity = CardContrast.veil(backdrop.ink, worst, backdrop.shield, catalogue.contrast)

        return if (opacity == 0) null else contrastBand(backdrop, top, bottom, opacity)
    }

    private fun contrastBand(backdrop: CoverBackdrop, top: Int, bottom: Int, opacity: Int): ContrastBand {
        val shield = backdrop.shield
        val full = Color.argb(opacity, Color.red(shield), Color.green(shield), Color.blue(shield))
        val clear = full and 0xFFFFFF
        val fade = catalogue.typography.bodyGap * 2f
        val height = bottom - top + fade * 4
        val edge = fade / height
        val shader = LinearGradient(0f, top - fade * 2, 0f, bottom + fade * 2,
            intArrayOf(clear, clear, full, full, clear, clear),
            floatArrayOf(0f, edge, edge * 2, 1f - edge * 2, 1f - edge, 1f), Shader.TileMode.CLAMP)
        val area = RectF(0f, (top - fade).coerceAtLeast(0f), backdrop.width,
            (bottom + fade).coerceAtMost(backdrop.height))

        // The gradient runs a fade beyond the band on each side: the GPU drew its last stop as an opaque line.
        return ContrastBand(area, Paint().apply { this.shader = shader })
    }

    private fun fade(frame: CardComposition, plan: CardPlan): Paint? {
        val body = plan.body.takeIf { it.clipped } ?: return null
        val end = body.bottom.toFloat()
        val start = end - frame.typography.fade

        return Paint().apply {
            shader = LinearGradient(0f, start, 0f, end, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
    }
}

/** The rows the letters cover: from the body to the details, or around every block once a finger moved one. */
private fun lettered(plan: CardPlan, layers: List<SceneLayer>): IntRange {
    if (layers.none { it.moved }) return plan.body.top..plan.blocks.last().bottom

    return layers.minOf { it.placed.top }.toInt()..layers.maxOf { it.placed.bottom }.roundToInt()
}

private fun framing(frame: CardComposition, picture: CardPicture) = CardFraming(
    picture.focusX ?: frame.template.focus.first(),
    picture.focusY ?: frame.template.focus.last(),
    picture.zoom.coerceIn(CardFraming.MIN_ZOOM, CardFraming.MAX_ZOOM),
)

private fun extremeColor(bitmap: Bitmap, region: Rect, darkInk: Boolean): Int {
    if (region.isEmpty) return if (darkInk) Color.WHITE else Color.BLACK

    val row = IntArray(region.width())
    val invert = if (darkInk) 0xFFFFFF else 0
    var red = 0
    var green = 0
    var blue = 0

    for (y in region.top until region.bottom) {
        bitmap.getPixels(row, 0, row.size, region.left, y, row.size, 1)

        for (color in row) {
            val sample = color xor invert
            red = maxOf(red, Color.red(sample))
            green = maxOf(green, Color.green(sample))
            blue = maxOf(blue, Color.blue(sample))
        }
    }

    return Color.rgb(red, green, blue) xor invert
}
