package com.novelrealm.mobile.core.data.cardprint.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlin.math.roundToInt

/** Prints a scene into a bitmap [width] pixels wide, through the painter the stage draws with. */
internal class CardPrinter(private val painter: CardPainter = CardPainter()) {
    fun print(scene: CardScene, width: Int = scene.width): Bitmap {
        val scale = width.toFloat() / scene.width
        val bitmap = Bitmap.createBitmap(width, (scene.height * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        painter.draw(canvas, scene)

        return bitmap
    }
}
