package com.novelrealm.mobile.core.data.cardprint.printing

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withTranslation
import com.novelrealm.mobile.core.data.cardprint.artwork.alpha
import com.novelrealm.mobile.core.data.cardprint.composition.CardBlock
import com.novelrealm.mobile.core.data.cardprint.composition.CardComposition
import com.novelrealm.mobile.core.data.cardprint.composition.CardMeasure
import com.novelrealm.mobile.core.data.cardprint.composition.CardRole
import com.novelrealm.mobile.core.data.cardprint.composition.CardRun
import com.novelrealm.mobile.core.data.cardprint.composition.CardWords
import com.novelrealm.mobile.core.data.cardprint.composition.WORDMARK

private const val SHORT_LINES = 5
private const val TITLE_WEIGHT = 600
private const val REGULAR_WEIGHT = 400
private const val GHOST_ALPHA = 0.30f
private const val PLACEHOLDER_ALPHA = 0.40f
private const val LIGHT_INK = 0.5f
private const val WORDMARK_ALPHA = 0.5f

/** The wordmark at the end of the details: its own face, size and colour inside the details' layout. */
private class WordmarkSpan(private val face: Typeface, private val size: Float, private val color: Int) :
    MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) {
        paint.typeface = face
        paint.textSize = size
    }

    override fun updateDrawState(paint: TextPaint) {
        updateMeasureState(paint)
        paint.color = color
    }
}

/** The letters of a card: one [StaticLayout] per block, the marks and the faint runs of the body as spans. */
internal class CardLettering(
    private val frame: CardComposition,
    private val fonts: CardFonts,
    val ink: Int,
    private val words: CardWords,
) {
    private val layouts = mutableMapOf<CardRun, StaticLayout>()
    private val align = frame.type.align

    private var centeredGroup = false

    fun measure(run: CardRun): CardMeasure = layout(run).let { CardMeasure(it.height, it.lineCount) }

    fun alignGroup(bodyLines: Int) {
        centeredGroup = align == "center" || (align == "center-short" && bodyLines <= SHORT_LINES)

        if (centeredGroup && align == "center-short") layouts.clear()
    }

    fun ruleLeft(title: CardRun): Float {
        val width = frame.typography.ruleWidth
        val layout = layout(title)
        val startsRight = (layout.getParagraphDirection(0) < 0) xor (align == "end")

        return frame.column.left + when {
            centeredGroup -> (frame.column.width - width) / 2f
            startsRight -> (frame.column.width - width).toFloat()
            else -> 0f
        }
    }

    fun draw(canvas: Canvas, block: CardBlock) {
        canvas.withTranslation(frame.column.left.toFloat(), block.top.toFloat()) { layout(block.run).draw(this) }
    }

    fun layout(run: CardRun): StaticLayout = layouts.getOrPut(run) {
        val paint = paint(run)
        val text = when (run.role) {
            CardRole.BODY -> bodyText(run.text)
            CardRole.DETAILS -> signed(run.text)
            CardRole.TITLE -> run.text
        }

        val alignment = when {
            centeredGroup || align == "center" -> Layout.Alignment.ALIGN_CENTER
            align == "end" -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }

        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, frame.column.width)
            .setAlignment(alignment)
            .setIncludePad(true)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setLineSpacing(run.size * run.leading - (paint.descent() - paint.ascent()), 1f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setUseLineSpacingFromFallbacks(true)

        // The strategies are LineBreaker's since Android 10; an older system breaks the lines simply.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
        }

        builder.build()
    }

    private fun paint(run: CardRun): TextPaint {
        val body = run.role == CardRole.BODY
        val type = frame.type
        val weight = when (run.role) {
            CardRole.BODY -> type.weight
            CardRole.TITLE -> TITLE_WEIGHT
            CardRole.DETAILS -> REGULAR_WEIGHT
        }

        val family = if (body) type.family else "figtree"

        return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = fonts.face(family, weight, body && type.italic)
            textSize = run.size.toFloat()
            color = ink
        }
    }

    private fun signed(text: String): CharSequence = SpannableString(text).apply {
        val start = text.length - WORDMARK.length
        val size = frame.typography.wordmark.toFloat()
        val mark = WordmarkSpan(fonts.face("figtree", TITLE_WEIGHT, false), size, alpha(ink, WORDMARK_ALPHA))

        if (start >= 0) setSpan(mark, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun bodyText(text: String): CharSequence {
        if (words.marks.isEmpty() && words.ghosts.isEmpty() && !words.placeholder) return text

        val colors = frame.catalogue.colors
        val mark = (if (Color.luminance(ink) > LIGHT_INK) colors.markLight else colors.markDark).toColorInt()

        return SpannableString(text).apply {
            fun paint(range: IntRange, span: Any) {
                if (range.first >= 0 && range.last < text.length && !range.isEmpty()) {
                    setSpan(span, range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

            if (words.placeholder) paint(text.indices, ForegroundColorSpan(alpha(ink, PLACEHOLDER_ALPHA)))

            words.ghosts.forEach { paint(it, ForegroundColorSpan(alpha(ink, GHOST_ALPHA))) }
            words.marks.forEach { paint(it, BackgroundColorSpan(mark)) }
        }
    }
}
