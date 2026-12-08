package com.novelrealm.mobile.core.data.cardprint.printing

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import androidx.core.graphics.withSave
import com.novelrealm.mobile.core.data.cardprint.arrangement.SceneLayer
import com.novelrealm.mobile.core.data.cardprint.artwork.CardFraming
import com.novelrealm.mobile.core.data.cardprint.composition.CardBlock
import com.novelrealm.mobile.core.data.cardprint.composition.CardRole
import com.novelrealm.mobile.core.data.cardprint.composition.graphemeRange
import com.novelrealm.mobile.core.data.quotecard.CardLayer

/** The parts of a card a finger can touch. */
internal enum class CardRegion { BODY, SIGNATURE, BACKDROP }

/** Where an offset of the body sits on the card, in card pixels: its caret from [top] to [bottom] at [x]. */
internal data class CardCaret(val x: Float, val top: Float, val bottom: Float)

/**
 * Draws a [CardScene] on any canvas, in card pixels: the stage scales the canvas to the screen and the export draws on
 * a bitmap of the card's own size. It allocates nothing while drawing; [framing] replaces the framing of the scene
 * while a finger moves the picture, and [moving] the place of the block a finger moves.
 */
internal class CardPainter {
    private val rule = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, scene: CardScene, framing: CardFraming? = null, moving: SceneLayer? = null) {
        val backdrop = scene.backdrop
        backdrop.drawBase(canvas)
        backdrop.drawPicture(canvas, framing ?: scene.framing)
        backdrop.drawOverlays(canvas)
        scene.band?.let { canvas.drawRect(it.area, it.paint) }
        scene.layers.forEach { drawLayer(canvas, scene, moving?.takeIf { moved -> moved.layer == it.layer } ?: it) }
    }

    /** The part under a point of the card, each block found where a finger may have moved it. */
    fun regionAt(scene: CardScene, x: Float, y: Float): CardRegion {
        val body = scene.layer(CardLayer.BODY)?.toHome(x, y) ?: PointF(x, y)
        val credits = scene.layers.filter { it.layer != CardLayer.BODY }.map { it.toHome(x, y) }

        return when {
            scene.body.contains(body.x, body.y) -> CardRegion.BODY
            credits.any { scene.credits.contains(it.x, it.y) } -> CardRegion.SIGNATURE
            else -> CardRegion.BACKDROP
        }
    }

    /** The offset of the body under a point of the card, snapped to a grapheme, or null outside the body. */
    fun offsetAt(scene: CardScene, point: PointF): Int? {
        val home = scene.layer(CardLayer.BODY)?.toHome(point.x, point.y) ?: point

        if (!scene.body.contains(home.x, home.y)) return null

        val layout = scene.setting.letters.layout(scene.plan.body.run)
        val line = layout.getLineForVertical((home.y - scene.body.top).toInt())
        val offset = layout.getOffsetForHorizontal(line, home.x - scene.body.left)
        val text = scene.plan.body.run.text

        return if (offset >= text.length) text.length else graphemeRange(text, offset, offset).first
    }

    fun caretAt(scene: CardScene, offset: Int): CardCaret {
        val layout = scene.setting.letters.layout(scene.plan.body.run)
        val clamped = offset.coerceIn(0, layout.text.length)
        val line = layout.getLineForOffset(clamped)
        val x = scene.body.left + layout.getPrimaryHorizontal(clamped)
        val top = scene.body.top + layout.getLineTop(line)
        val bottom = scene.body.top + layout.getLineBottom(line)
        val body = scene.layer(CardLayer.BODY) ?: return CardCaret(x, top, bottom)
        val start = body.fromHome(x, top)

        return CardCaret(start.x, start.y, body.fromHome(x, bottom).y)
    }

    /** One block where its layer stands; a line of the details is cut out of the details' block. */
    private fun drawLayer(canvas: Canvas, scene: CardScene, layer: SceneLayer) {
        canvas.withSave {
            val home = layer.home

            if (layer.moved) {
                translate(layer.placed.centerX, layer.placed.centerY)
                scale(layer.scale, layer.scale)
                translate(-home.centerX, -home.centerY)
            }

            when (layer.layer) {
                CardLayer.BODY -> drawBlock(this, scene, scene.plan.body)
                CardLayer.TITLE -> {
                    drawRule(this, scene)
                    drawBlock(this, scene, scene.plan.title)
                }
                else -> {
                    clipRect(0f, home.top, scene.width.toFloat(), home.bottom)
                    drawBlock(this, scene, scene.plan.blocks.last())
                }
            }
        }
    }

    private fun drawRule(canvas: Canvas, scene: CardScene) {
        val type = scene.frame.typography
        val title = scene.plan.title
        val top = title.top - type.bodyGap / 2f
        val left = scene.setting.letters.ruleLeft(title.run)
        rule.color = scene.setting.letters.ink

        canvas.drawRect(left, top, left + type.ruleWidth, top + type.ruleHeight, rule)
    }

    private fun drawBlock(canvas: Canvas, scene: CardScene, block: CardBlock) {
        val letters = scene.setting.letters

        if (block.run.role != CardRole.BODY || !block.clipped) return letters.draw(canvas, block)

        val body = scene.body
        val layer = canvas.saveLayer(body, null)
        canvas.clipRect(body)
        letters.draw(canvas, block)
        scene.fade?.let { canvas.drawRect(body, it) }
        canvas.restoreToCount(layer)
    }
}
