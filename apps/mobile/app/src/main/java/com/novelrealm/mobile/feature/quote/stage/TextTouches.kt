package com.novelrealm.mobile.feature.quote.stage

import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.novelrealm.mobile.core.data.cardprint.composition.wordAt
import com.novelrealm.mobile.core.data.cardprint.composition.wordRanges
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.drafting.movedTrim
import com.novelrealm.mobile.core.data.cardprint.drafting.steppedTrim
import com.novelrealm.mobile.core.data.cardprint.drafting.toggleMark
import com.novelrealm.mobile.core.data.cardprint.printing.CardPainter
import com.novelrealm.mobile.core.data.cardprint.printing.CardRegion
import com.novelrealm.mobile.core.data.quotecard.CardRange
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.designsystem.editor.NrTrimHandle
import com.novelrealm.mobile.core.designsystem.editor.drawTrimHandle
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.forge.ForgeTool
import kotlin.math.roundToInt

private val HIT_RADIUS = NrSize.touch / 2

/** What a finger or a screen reader needs to trim and mark the text: the words, the range kept, and the way back. */
private class TextTools(val haptics: NrHaptics, private val latest: State<StageContext>) {
    val context: StageContext get() = latest.value
    val painter = CardPainter()
    val state get() = context.state
    val original get() = state.passage.original
    val words by lazy { wordRanges(original) }
    val kept: CardRange get() = state.card?.kept ?: CardRange(0, original.length)
    val trimming: Boolean get() = state.card?.rewrite == null

    fun trim(range: CardRange, final: Boolean) = context.onAction(ForgeAction.Edit(CardEdit.Trim(range), final))

    fun step(start: Boolean, forward: Boolean): Boolean {
        trim(steppedTrim(words, kept, start, forward), final = true)

        return true
    }

    /** The handle of the [start] of the range, or of its end, on a canvas [width] pixels wide. */
    fun handle(start: Boolean, width: Int): NrTrimHandle? {
        val scene = state.scenes.current?.scene ?: return null
        val caret = painter.caretAt(scene, if (start) kept.start else kept.end)
        val ratio = width.toFloat() / scene.width

        return NrTrimHandle(Offset(caret.x * ratio, caret.top * ratio), Offset(caret.x * ratio, caret.bottom * ratio),
            start)
    }

    /** The point of the card under a point of the canvas, [width] pixels wide. */
    fun onCard(point: Offset, width: Int): PointF {
        val ratio = (state.scenes.current?.scene?.width ?: width).toFloat() / width

        return PointF(point.x * ratio, point.y * ratio)
    }

    /** A tap: a word of the text is marked or unmarked, the credits open the signature, the rest closes the tool. */
    fun tap(point: PointF) {
        val scene = state.scenes.current?.scene ?: return
        val card = state.card ?: return

        when (painter.regionAt(scene, point.x, point.y)) {
            CardRegion.SIGNATURE -> context.onAction(ForgeAction.Tool(ForgeTool.SIGNATURE))
            CardRegion.BACKDROP -> context.onAction(ForgeAction.Tool(null))
            CardRegion.BODY -> painter.offsetAt(scene, point)?.let { mark(it, card.rewrite ?: original) }
        }
    }

    /** The kept range once the handle is dragged to [point] of the card, or null outside the text. */
    fun dragged(start: Boolean, point: PointF): CardRange? {
        val scene = state.scenes.current?.scene ?: return null
        val inside = PointF(point.x.coerceIn(scene.body.left, scene.body.right - 1),
            point.y.coerceIn(scene.body.top, scene.body.bottom - 1))

        return painter.offsetAt(scene, inside)?.let { movedTrim(words, kept, start, it) }
    }

    private fun mark(offset: Int, text: String) {
        val range = wordAt(wordRanges(text), offset)?.let { CardRange(it.first, it.last + 1) }
        val card = state.card

        if (range == null || card == null || !markable(card, range)) return

        if (toggleMark(card.marks, range, text) == null) {
            haptics.reject()
        } else {
            context.onAction(ForgeAction.Edit(CardEdit.Mark(range)))
        }
    }

    /** A word is marked in the passage or in a text rewritten, not in a blank one, and only among the words kept. */
    private fun markable(card: QuoteCard, range: CardRange): Boolean =
        card.rewrite?.isBlank() != true && (!trimming || (range.start >= kept.start && range.end <= kept.end))
}

/**
 * The card while the excerpt of the text tool is open: the whole passage, the words left out faint, two handles to
 * trim it, and a tap on a word to mark it.
 */
@Composable
internal fun TextStage(context: StageContext, modifier: Modifier = Modifier) {
    val haptics = rememberNrHaptics()
    val latest = rememberUpdatedState(context)
    val tools = remember(haptics) { TextTools(haptics, latest) }

    Box(modifier.fillMaxSize()
        .pointerInput(tools) { handleGestures(tools) }
        .pointerInput(tools) { detectTapGestures { tools.tap(tools.onCard(it, size.width)) } }) {
        FadingScene(context)

        if (tools.trimming) Handles(tools, context)
    }
}

/** The two handles; [context] is passed for the handles to follow every change of the card. */
@Composable
private fun Handles(tools: TextTools, context: StageContext) {
    val color = MaterialTheme.colorScheme.primary

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth
        val start = remember(context, width) { tools.handle(true, width) }
        val end = remember(context, width) { tools.handle(false, width) }

        Canvas(Modifier.fillMaxSize()) {
            listOfNotNull(start, end).forEach { drawTrimHandle(it, color) }
        }

        start?.let { HandleTarget(tools, true, it) }
        end?.let { HandleTarget(tools, false, it) }
    }
}

/** The handle as a screen reader finds it, with a word to the left or to the right as its actions. */
@Composable
private fun HandleTarget(tools: TextTools, start: Boolean, handle: NrTrimHandle) {
    val half = with(LocalDensity.current) { HIT_RADIUS.roundToPx() }
    val description = stringResource(if (start) R.string.reader_quote_beginning_description
        else R.string.reader_quote_end_description)
    val previousWord = stringResource(R.string.reader_quote_previous_word_description)
    val nextWord = stringResource(R.string.reader_quote_next_word_description)

    Box(Modifier.offset { IntOffset(handle.bottom.x.roundToInt() - half, handle.bottom.y.roundToInt() - half) }
        .size(NrSize.touch)
        .semantics {
            contentDescription = description
            customActions = listOf(
                CustomAccessibilityAction(previousWord) { tools.step(start, forward = false) },
                CustomAccessibilityAction(nextWord) { tools.step(start, forward = true) },
            )
        })
}

/** A finger that lands on a handle drags it from word to word; any other touch is left to the taps. */
private suspend fun PointerInputScope.handleGestures(tools: TextTools) {
    val reach = HIT_RADIUS.toPx()

    awaitEachGesture {
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        val start = listOf(true, false).firstOrNull { side ->
            tools.handle(side, size.width)?.let { (it.knob(reach / 2) - down.position).getDistance() < reach } == true
        } ?: return@awaitEachGesture

        down.consume()

        var range = tools.kept

        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            change.consume()

            val moved = tools.dragged(start, tools.onCard(change.position, size.width))

            if (change.pressed && moved != null && moved != range) {
                range = moved
                tools.haptics.textHandleMove()
                tools.trim(range, final = false)
            }
        } while (change.pressed)

        tools.trim(range, final = true)
    }
}
