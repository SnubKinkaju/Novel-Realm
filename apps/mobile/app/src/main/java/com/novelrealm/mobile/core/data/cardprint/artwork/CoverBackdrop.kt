package com.novelrealm.mobile.core.data.cardprint.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.novelrealm.mobile.core.data.cardprint.composition.CardColors
import com.novelrealm.mobile.core.data.cardprint.composition.CardComposition
import com.novelrealm.mobile.core.data.cardprint.composition.CardContrast
import com.novelrealm.mobile.core.data.quotecard.CardTint
import kotlin.math.max
import kotlin.math.roundToInt

private const val PALETTE_BASE = 0.70f
private const val PANEL_BASE = 0.85f
private const val TINT_DEPTH = 0.30f
private const val LIGHT_LUMINANCE = 0.4
private const val CHANNEL_MAX = 255

/** Where the picture sits in its area: the focus from 0 to 1 on each axis, and a zoom from 1 to 1.8. */
internal data class CardFraming(val x: Float, val y: Float, val zoom: Float) {
    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 1.8f
    }
}

/** The colours of a backdrop once the tint is applied to the role its template gives it. */
internal data class BackdropTone(val top: Int, val bottom: Int, val veil: Int, val light: Boolean) {
    companion object {
        fun of(role: String, tint: CardTint, palette: CoverPalette, colors: CardColors): BackdropTone {
            val night = Color.parseColor(colors.night)
            val chosen = chosenColor(tint, palette, colors)
            val (top, bottom) = when (role) {
                "panel" -> (chosen ?: CardContrast.mix(palette.first, night, PANEL_BASE)).let { it to it }
                "gradient" -> if (chosen == null) {
                    palette.second to CardContrast.mix(palette.first, night, PALETTE_BASE)
                } else {
                    chosen to CardContrast.mix(chosen, night, TINT_DEPTH)
                }
                "paper" -> (chosen ?: Color.parseColor(colors.paper)).let { it to it }
                else -> (chosen ?: night).let { it to it }
            }

            val under = CardContrast.mix(top, bottom, 0.5f)
            val light = CardContrast.luminance(under) >= LIGHT_LUMINANCE

            return BackdropTone(top, bottom, if (role == "gradient") shieldOf(light) else top, light)
        }

        private fun chosenColor(tint: CardTint, palette: CoverPalette, colors: CardColors): Int? = when (tint) {
            CardTint.AUTO -> null
            CardTint.PAPER -> Color.parseColor(colors.paper)
            CardTint.NIGHT -> Color.parseColor(colors.night)
            CardTint.PALETTE_1 -> palette.colors.getOrElse(0) { palette.first }
            CardTint.PALETTE_2 -> palette.colors.getOrElse(1) { palette.second }
            CardTint.PALETTE_3 -> palette.colors.getOrElse(2) { palette.second }
        }

        fun shieldOf(light: Boolean): Int = if (light) Color.WHITE else Color.BLACK
    }
}

/**
 * The backdrop of a card, built once per scene with its paints and shaders: [drawPicture] places the picture with a
 * framing, so a framing gesture redraws it through a matrix, and [drawOverlays] lays the veils and the ambiance over
 * it.
 */
internal class CoverBackdrop(
    val frame: CardComposition,
    private val picture: Bitmap?,
    val palette: CoverPalette,
    val tone: BackdropTone,
) {
    val width = frame.format.width.toFloat()
    val height = frame.format.height.toFloat()
    val bounds = RectF(0f, 0f, width, height)
    val colors = frame.catalogue.colors
    val light = tone.light
    val ink = Color.parseColor(if (light) colors.ink else colors.ivory)
    val shield = BackdropTone.shieldOf(light)
    val pictureArea: RectF? = pictureArea(frame)
    val framing = CardFraming(frame.template.focus.first(), frame.template.focus.last(), 1f)
    val hasPicture: Boolean get() = picture != null && pictureArea != null
    private val role = frame.template.tintRole
    private val placed = RectF()
    private val pictureFill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val windowFill = Paint().apply { color = palette.first }
    private val base = gradient(tone.top, tone.bottom)
    private val veil = frame.template.veil.let { gradient(alpha(tone.veil, it.first()), alpha(tone.veil, it.last())) }
    private val grain = if (role == "paper") grainPaint() else null
    private val ambiance = CardAmbiance(frame.template, frame.catalogue.effects, bounds, palette)

    fun draw(canvas: Canvas, framing: CardFraming = this.framing) {
        drawBase(canvas)
        drawPicture(canvas, framing)
        drawOverlays(canvas)
    }

    fun drawBase(canvas: Canvas) {
        canvas.drawRect(bounds, base)

        if (role == "panel") pictureArea?.let { canvas.drawRect(it, windowFill) }
    }

    fun drawPicture(canvas: Canvas, framing: CardFraming) {
        val image = picture ?: return
        val area = pictureArea ?: return
        val scale = max(area.width() / image.width, area.height() / image.height) * framing.zoom
        val drawnWidth = image.width * scale
        val drawnHeight = image.height * scale
        val x = area.left - (drawnWidth - area.width()) * framing.x
        val y = area.top - (drawnHeight - area.height()) * framing.y
        placed.set(x, y, x + drawnWidth, y + drawnHeight)

        val saved = canvas.save()
        canvas.clipRect(area)
        canvas.drawBitmap(image, null, placed, pictureFill)
        canvas.restoreToCount(saved)
    }

    /**
     * The framing after a finger moved the picture by [dx] and [dy] card pixels and pinched it by [zoomBy], clamped
     * so that the picture always covers its area.
     */
    fun moved(framing: CardFraming, dx: Float, dy: Float, zoomBy: Float): CardFraming {
        val image = picture
        val area = pictureArea

        if (image == null || area == null) return framing

        val zoom = (framing.zoom * zoomBy).coerceIn(CardFraming.MIN_ZOOM, CardFraming.MAX_ZOOM)
        val scale = max(area.width() / image.width, area.height() / image.height) * zoom
        val spareX = image.width * scale - area.width()
        val spareY = image.height * scale - area.height()
        val x = if (spareX > 0f) (framing.x - dx / spareX).coerceIn(0f, 1f) else framing.x
        val y = if (spareY > 0f) (framing.y - dy / spareY).coerceIn(0f, 1f) else framing.y

        return CardFraming(x, y, zoom)
    }

    fun drawOverlays(canvas: Canvas) {
        grain?.let { canvas.drawRect(bounds, it) }

        if (role != "panel") canvas.drawRect(bounds, veil)

        ambiance.draw(canvas)
    }

    private fun gradient(top: Int, bottom: Int): Paint =
        Paint().apply { shader = LinearGradient(0f, 0f, 0f, height, top, bottom, Shader.TileMode.CLAMP) }

    private fun grainPaint(): Paint {
        val strength = frame.catalogue.effects.getValue("grain").first()

        return Paint().apply { shader = grainShader(strength, palette) }
    }
}

/** Where the picture of a template sits on the card: the whole card, the window, or nowhere. */
internal fun pictureArea(frame: CardComposition): RectF? {
    val panel = frame.panel
    val width = frame.format.width.toFloat()
    val height = frame.format.height.toFloat()

    return when (frame.template.picture) {
        "full" -> RectF(0f, 0f, width, height)
        "window" -> if (panel.left > 0) RectF(0f, 0f, panel.left.toFloat(), height) else RectF(0f, 0f, width,
            panel.top.toFloat())
        else -> null
    }
}

internal fun alpha(color: Int, fraction: Float): Int =
    Color.argb((fraction * CHANNEL_MAX).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
