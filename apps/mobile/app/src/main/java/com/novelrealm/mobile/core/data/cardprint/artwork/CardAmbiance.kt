package com.novelrealm.mobile.core.data.cardprint.artwork

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.novelrealm.mobile.core.data.cardprint.composition.CardTemplate
import kotlin.math.hypot
import kotlin.random.Random

private const val GLOW_X = 0.24f
private const val GLOW_Y = 0.18f
private const val GLOW_RADIUS = 0.85f
private const val VIGNETTE_STOP = 0.45f
private const val SHEEN_START = 0.50f
private const val SHEEN_DROP = 0.22f
private const val SHEEN_PEAK = 0.55f
private const val GRAIN_SIDE = 96

/** The light effect of a template over its backdrop, its shader built once for the scene. */
internal class CardAmbiance(template: CardTemplate, effects: Map<String, List<Float>>, bounds: RectF,
    palette: CoverPalette) {
    private val paint: Paint? = shader(template.effect, effects[template.effect]?.getOrNull(template.intensity) ?: 0f,
        bounds, palette)?.let { Paint().apply { shader = it } }
    private val area = bounds

    fun draw(canvas: Canvas) {
        paint?.let { canvas.drawRect(area, it) }
    }
}

private fun shader(effect: String, strength: Float, bounds: RectF, palette: CoverPalette): Shader? {
    if (strength <= 0f) return null

    val width = bounds.width()
    val height = bounds.height()
    val clear = Color.TRANSPARENT
    val clamp = Shader.TileMode.CLAMP

    return when (effect) {
        "glow" -> RadialGradient(width * GLOW_X, height * GLOW_Y, width * GLOW_RADIUS,
            alpha(palette.second, strength), alpha(palette.second, 0f), clamp)
        "grain" -> grainShader(strength, palette)
        "vignette" -> RadialGradient(width / 2f, height / 2f, hypot(width, height) / 2f,
            intArrayOf(clear, clear, alpha(Color.BLACK, strength)), floatArrayOf(0f, VIGNETTE_STOP, 1f), clamp)
        "sheen" -> LinearGradient(width * SHEEN_START, 0f, width, height * SHEEN_DROP,
            intArrayOf(clear, alpha(Color.WHITE, strength), clear), floatArrayOf(0f, SHEEN_PEAK, 1f), clamp)
        "gradient" -> LinearGradient(0f, 0f, width, height, alpha(palette.second, strength),
            alpha(palette.first, strength), clamp)
        else -> null
    }
}

internal fun grainShader(strength: Float, palette: CoverPalette): BitmapShader {
    val random = Random(palette.first xor palette.second)
    val pixels = IntArray(GRAIN_SIDE * GRAIN_SIDE) {
        alpha(if (random.nextBoolean()) Color.WHITE else Color.BLACK, random.nextFloat() * strength)
    }

    val tile = Bitmap.createBitmap(pixels, GRAIN_SIDE, GRAIN_SIDE, Bitmap.Config.ARGB_8888)

    return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}
