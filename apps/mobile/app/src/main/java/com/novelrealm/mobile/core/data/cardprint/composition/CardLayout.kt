package com.novelrealm.mobile.core.data.cardprint.composition

import com.novelrealm.mobile.core.data.quotecard.CardAlign
import com.novelrealm.mobile.core.data.quotecard.CardFamily
import com.novelrealm.mobile.core.data.quotecard.CardLook
import kotlin.math.roundToInt

internal const val CARD_LIMIT = 500

/** Printed at the end of the details of every card, so that a card that travels leads back to the app. */
internal const val WORDMARK = "Novel Realm"
private const val WORDMARK_GAP = "\u2003"

private const val LEFT = 0
private const val TOP = 1
private const val RIGHT = 2
private const val BOTTOM = 3
private const val INSET = 4
private const val CENTRE = 5

internal data class CardArea(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/** The type of the body once the overrides of a look are applied to its template. */
internal data class CardType(val family: String, val weight: Int, val italic: Boolean, val align: String) {
    companion object {
        fun of(template: CardTemplate, look: CardLook): CardType = CardType(
            family = when (look.family) {
                CardFamily.SERIF -> "spectral"
                CardFamily.SANS -> "figtree"
                null -> template.font
            },
            weight = template.weight,
            italic = look.italic ?: false,
            align = when (look.align) {
                CardAlign.START -> "start"
                CardAlign.CENTER -> "center"
                CardAlign.END -> "end"
                null -> template.align
            },
        )
    }
}

internal class CardComposition(val catalogue: CardCatalogue, val template: CardTemplate, formatKey: String,
    val type: CardType) {
    val formatKey = formatKey.takeIf { it in catalogue.formats } ?: catalogue.defaultFormat
    val format = catalogue.formats.getValue(this.formatKey)
    private val layout = template.layouts.getValue(this.formatKey)
    val panel = CardArea(
        (layout[LEFT] * format.width).roundToInt(), (layout[TOP] * format.height).roundToInt(),
        (layout[RIGHT] * format.width).roundToInt(), (layout[BOTTOM] * format.height).roundToInt(),
    )

    private val inset = layout[INSET].roundToInt()
    val column = CardArea(
        panel.left + inset, maxOf(panel.top + inset, format.safeTop),
        panel.right - inset, minOf(panel.bottom - inset, format.height - format.safeBottom),
    )

    val center = layout[CENTRE]
    val typography = catalogue.typography

    fun with(formatKey: String) = CardComposition(catalogue, template, formatKey, type)
}

internal enum class CardRole { BODY, TITLE, DETAILS }

internal data class CardRun(val role: CardRole, val text: String, val size: Int, val leading: Float)
internal data class CardMeasure(val height: Int, val lines: Int)

/** A block of text; [visible] is its height on the card, shorter than measured when the body overflows. */
internal data class CardBlock(val run: CardRun, val top: Int, val measure: CardMeasure,
    val visible: Int = measure.height) {
    val bottom: Int get() = top + visible
    val clipped: Boolean get() = visible < measure.height
}

internal data class CardPlan(val blocks: List<CardBlock>, val fits: Boolean) {
    val body: CardBlock get() = blocks.first()
    val title: CardBlock get() = blocks[1]
}

/**
 * Sets the body as large as the template wants, then searches it down to the minimum size by bisection. A body that
 * does not fit even at the minimum keeps that size and is cut at the room left above the credits.
 */
internal class CardLayout(private val frame: CardComposition, private val measure: (CardRun) -> CardMeasure) {
    fun fit(words: CardWords): CardPlan {
        val type = frame.typography
        val title = CardRun(CardRole.TITLE, words.title, type.title, type.creditLeading)
        val signed = words.details + WORDMARK_GAP + WORDMARK
        val details = CardRun(CardRole.DETAILS, signed, type.credit, type.creditLeading)
        val credits = listOf(title, details).map { it to measure(it) }
        val room = frame.column.height - credits.sumOf { it.second.height } - type.bodyGap - type.creditGap
        val body = fitBody(words.body, room)
        val spare = room - body.second.height
        var top = frame.column.top + (spare.coerceAtLeast(0) * frame.center).roundToInt()
        val visible = minOf(body.second.height, room.coerceAtLeast(0))
        val blocks = (listOf(body) + credits).map { (run, metrics) ->
            val shown = if (run.role == CardRole.BODY) visible else metrics.height
            CardBlock(run, top, metrics, shown).also {
                top += shown + if (run.role == CardRole.BODY) type.bodyGap else type.creditGap
            }
        }

        val valid = words.body.isNotBlank() && words.body.length <= CARD_LIMIT && words.title.isNotBlank()

        return CardPlan(blocks, valid && spare >= 0)
    }

    private fun fitBody(text: String, room: Int): Pair<CardRun, CardMeasure> {
        val floor = frame.typography.minimum
        val nominal = frame.template.size.coerceAtLeast(floor)
        val full = candidate(text, nominal, floor to nominal)

        if (full.second.height <= room) return full

        var low = floor
        var high = nominal - 1
        var best = candidate(text, floor, floor to nominal)

        while (low <= high) {
            val middle = (low + high) / 2
            val trial = candidate(text, middle, floor to nominal)

            if (trial.second.height <= room) {
                best = trial
                low = middle + 1
            } else {
                high = middle - 1
            }
        }

        return best
    }

    private fun candidate(text: String, size: Int, bounds: Pair<Int, Int>): Pair<CardRun, CardMeasure> {
        val (floor, nominal) = bounds
        val share = if (nominal == floor) 1f else (size - floor).toFloat() / (nominal - floor)
        val typography = frame.typography
        val leading = typography.minimumLeading + (frame.template.leading - typography.minimumLeading) * share
        val run = CardRun(CardRole.BODY, text, size, leading)

        return run to measure(run)
    }
}
