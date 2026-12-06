package com.novelrealm.mobile.core.data.cardprint.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.novelrealm.mobile.core.data.cardprint.artwork.BackdropCache
import com.novelrealm.mobile.core.data.cardprint.artwork.BlurArea
import com.novelrealm.mobile.core.data.cardprint.artwork.alpha
import kotlin.math.max
import kotlin.math.min

private const val WIDTH = 1080
private const val HEIGHT = 1920

// The rows of Instagram's top bar and reply bar, those of the story format of the catalogue: the card floats clear of
// them, its own margin keeping its text off its edge.
private const val SAFE_TOP = 200f
private const val SAFE_BOTTOM = 200f
private const val SIDE = 72f
private const val CORNER = 24f
private const val SHADOW_BLUR = 32f
private const val SHADOW_ALPHA = 0.40f
private const val BLUR = 36
private const val NIGHT_VEIL = 0.55f

/** What a story is made of: the card, and the picture or the tint it floats on. */
internal data class StoryParts(val card: Bitmap, val picture: Bitmap?, val tint: Int, val night: Int)

/**
 * A 1080 x 1920 image for the stories: a 9:16 card as it is, any other card floating in the safe area over its
 * picture blurred under the night, or over its tint. The blur is kept in [blurs], the cache of the exporter that asks.
 */
internal object StoryWrap {
    fun wrap(parts: StoryParts, blurs: BackdropCache = BackdropCache()): Bitmap {
        if (parts.card.width * HEIGHT == parts.card.height * WIDTH) return parts.card

        val story = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(story)
        drawBackground(canvas, parts, blurs)
        drawCard(canvas, parts.card)

        return story
    }

    private fun drawBackground(canvas: Canvas, parts: StoryParts, blurs: BackdropCache) {
        val picture = parts.picture

        if (picture == null) return canvas.drawColor(parts.tint)

        val blurred = blurs.picture(picture, BlurArea(BLUR, WIDTH.toFloat(), HEIGHT.toFloat()))
        val scale = max(WIDTH.toFloat() / blurred.width, HEIGHT.toFloat() / blurred.height)
        val width = blurred.width * scale
        val height = blurred.height * scale
        val left = (WIDTH - width) / 2
        val top = (HEIGHT - height) / 2

        canvas.drawBitmap(blurred, null, RectF(left, top, left + width, top + height),
            Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawColor(alpha(parts.night, NIGHT_VEIL))
    }

    private fun drawCard(canvas: Canvas, card: Bitmap) {
        val room = RectF(SIDE, SAFE_TOP, WIDTH - SIDE, HEIGHT - SAFE_BOTTOM)
        val scale = min(room.width() / card.width, room.height() / card.height)
        val width = card.width * scale
        val height = card.height * scale
        val area = RectF(room.centerX() - width / 2, room.centerY() - height / 2, room.centerX() + width / 2,
            room.centerY() + height / 2)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            setShadowLayer(SHADOW_BLUR, 0f, 0f, alpha(Color.BLACK, SHADOW_ALPHA))
        }

        canvas.drawRoundRect(area, CORNER, CORNER, shadow)

        val saved = canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(area, CORNER, CORNER, Path.Direction.CW) })
        canvas.drawBitmap(card, null, area, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(saved)
    }
}
