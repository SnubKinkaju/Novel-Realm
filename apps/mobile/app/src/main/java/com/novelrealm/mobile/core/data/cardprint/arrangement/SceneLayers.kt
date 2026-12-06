package com.novelrealm.mobile.core.data.cardprint.arrangement

import android.graphics.PointF
import android.text.StaticLayout
import com.novelrealm.mobile.core.data.cardprint.composition.CardBlock
import com.novelrealm.mobile.core.data.cardprint.composition.CardComposition
import com.novelrealm.mobile.core.data.cardprint.printing.CardSetting
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement

/**
 * A text block of a scene: where the template sets it ([home]) and where it stands ([placed]), the same box scaled and
 * moved. A line of the details is drawn from the details' block, cut to its own rows.
 */
internal data class SceneLayer(val layer: CardLayer, val home: LayerBox, val placed: LayerBox) {
    val scale: Float get() = if (home.width > 0f) placed.width / home.width else 1f
    val moved: Boolean get() = placed != home

    /** The point of the template's place that stands under a point of the card. */
    fun toHome(x: Float, y: Float): PointF =
        PointF(home.centerX + (x - placed.centerX) / scale, home.centerY + (y - placed.centerY) / scale)

    /** The point of the card where a point of the template's place stands. */
    fun fromHome(x: Float, y: Float): PointF =
        PointF(placed.centerX + (x - home.centerX) * scale, placed.centerY + (y - home.centerY) * scale)
}

/** The blocks of a card as layers, each placed as the card's layout says, inside the safe area of its format. */
internal class SceneLayers(private val frame: CardComposition, private val setting: CardSetting) {
    val card = LayerBox(0f, 0f, frame.format.width.toFloat(), frame.format.height.toFloat())
    val safe = CardArrangement.safeArea(card)
    val story = CardArrangement.storyArea(card, frame.format.safeTop, frame.format.safeBottom)

    fun place(layout: Map<CardLayer, LayerPlacement>): List<SceneLayer> = homes().map { (layer, home) ->
        SceneLayer(layer, home, CardArrangement.place(home, layout[layer], safe))
    }

    private fun homes(): List<Pair<CardLayer, LayerBox>> {
        val plan = setting.plan
        val title = plan.title
        val rule = ruleBox(title)
        val body = CardLayer.BODY to rows(plan.body, 0 until layout(plan.body).lineCount)
        val heading = CardLayer.TITLE to rows(title, 0 until layout(title).lineCount).union(rule)

        return listOf(body, heading) + details(plan.blocks.last())
    }

    /** Each line of the details: its paragraphs, the page count of a long card going with the last one. */
    private fun details(block: CardBlock): List<Pair<CardLayer, LayerBox>> {
        val layout = layout(block)
        val text = block.run.text
        val kinds = setting.words.detailLayers
        var start = 0
        val lines = text.split('\n').mapIndexed { index, paragraph ->
            val first = layout.getLineForOffset(start)
            val last = layout.getLineForOffset((start + paragraph.length - 1).coerceAtLeast(start))
            start += paragraph.length + 1

            kinds.getOrElse(index) { kinds.last() } to first..last
        }

        return lines.groupBy({ it.first }, { it.second }).map { (kind, ranges) ->
            kind to rows(block, ranges.first().first..ranges.last().last)
        }
    }

    private fun rows(block: CardBlock, lines: IntRange): LayerBox {
        val layout = layout(block)
        val left = frame.column.left.toFloat()

        if (lines.isEmpty()) return LayerBox(left, block.top.toFloat(), left, block.top.toFloat())

        val top = block.top + layout.getLineTop(lines.first)
        val bottom = block.top + minOf(layout.getLineBottom(lines.last), block.visible)

        return LayerBox(left + lines.minOf { layout.getLineLeft(it) }, top.toFloat(),
            left + lines.maxOf { layout.getLineRight(it) }, bottom.toFloat())
    }

    private fun ruleBox(title: CardBlock): LayerBox {
        val type = frame.typography
        val left = setting.letters.ruleLeft(title.run)
        val top = title.top - type.bodyGap / 2f

        return LayerBox(left, top, left + type.ruleWidth, top + type.ruleHeight)
    }

    private fun layout(block: CardBlock): StaticLayout = setting.letters.layout(block.run)
}
