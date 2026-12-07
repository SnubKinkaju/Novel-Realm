package com.novelrealm.mobile.feature.quote.rewrite

import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.drafting.shownText
import com.novelrealm.mobile.core.data.cardprint.printing.CardPainter
import com.novelrealm.mobile.core.data.cardprint.printing.CardScene
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.feature.quote.forge.ForgeAction
import com.novelrealm.mobile.feature.quote.stage.SceneCanvas
import com.novelrealm.mobile.feature.quote.stage.StageContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** The caret's beat, as the system's own: on, then off, for this long each. */
private const val BLINK_MILLIS = 500L

/**
 * The card while its words are written anew, in place, as a story editor writes on its canvas: every keystroke sets
 * the card again, its letters shrinking to fit, and the caret blinks where the next letter goes on the card itself. A
 * tap on the words moves the caret there; a tap beside them, Back, or the keyboard going down ends the writing. The
 * keyboard types into a field the reader never sees, the card being its only face.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RewriteStage(context: StageContext, modifier: Modifier = Modifier) {
    val card = context.state.card ?: return
    val start = remember { card.shownText(context.state.passage.original) }
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    val focus = remember { FocusRequester() }
    val latest = rememberUpdatedState(context)
    val ime = rememberUpdatedState(WindowInsets.isImeVisible)
    val close = { latest.value.onAction(ForgeAction.Rewrite(false)) }

    SideEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(Unit) {
        snapshotFlow { ime.value }.first { it }
        snapshotFlow { ime.value }.first { !it }
        close()
    }

    Box(modifier.fillMaxSize().pointerInput(Unit) {
        detectTapGestures { point ->
            val scene = latest.value.state.scenes.current?.scene ?: return@detectTapGestures
            val offset = offsetAt(scene, value.text, point.x * scene.width / size.width,
                point.y * scene.width / size.width) ?: return@detectTapGestures close()

            value = value.copy(selection = TextRange(offset))
            focus.requestFocus()
        }
    }) {
        context.state.scenes.current?.scene?.let { scene ->
            SceneCanvas(scene)
            Caret(scene, value, Modifier.fillMaxSize())
        }

        HiddenField(value, { typed ->
            val changed = typed.text != value.text
            value = typed

            if (changed) latest.value.onAction(ForgeAction.Edit(CardEdit.Rewrite(typed.text)))
        }, Modifier.focusRequester(focus))
    }
}

/** The field the keyboard types into, out of sight; it keeps the words within the length of a quote. */
@Composable
private fun HiddenField(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(value, { typed ->
        val text = typed.text.take(QuoteCard.MAX_LENGTH)

        onValueChange(typed.copy(text = text, selection = TextRange(typed.selection.start.coerceAtMost(text.length),
            typed.selection.end.coerceAtMost(text.length))))
    }, modifier.size(NrSpace.hair).alpha(0f), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
}

/** The caret on the card, where the selection ends, blinking and held lit while the reader types or moves it. */
@Composable
private fun Caret(scene: CardScene, value: TextFieldValue, modifier: Modifier = Modifier) {
    val painter = remember { CardPainter() }
    val color = MaterialTheme.colorScheme.primary
    val lit = remember { mutableFloatStateOf(1f) }

    LaunchedEffect(value.text, value.selection) {
        lit.floatValue = 1f

        while (true) {
            delay(BLINK_MILLIS)
            lit.floatValue = 1f - lit.floatValue
        }
    }

    Canvas(modifier) {
        val offset = caretIn(scene, value) ?: return@Canvas
        val caret = painter.caretAt(scene, offset)
        val visible = scene.layer(CardLayer.BODY)?.placed?.let { caret.top < it.bottom } ?: true
        val ratio = size.width / scene.width

        if (!visible) return@Canvas

        drawLine(color.copy(alpha = lit.floatValue), Offset(caret.x * ratio, caret.top * ratio),
            Offset(caret.x * ratio, caret.bottom * ratio), NrLayout.focusStroke.toPx(), StrokeCap.Round)
    }
}

/**
 * The offset of the page shown where the caret of [value] stands: the card may show one page of a long text, or the
 * words typed a moment before the scene of the latest ones is set.
 */
private fun caretIn(scene: CardScene, value: TextFieldValue): Int? {
    if (scene.setting.words.placeholder) return 0

    val page = scene.plan.body.run.text
    val start = value.text.indexOf(page)

    return if (start < 0) null else (value.selection.end - start).coerceIn(0, page.length)
}

/** The offset of [text] under a point of the card, or null beside the words. */
private fun offsetAt(scene: CardScene, text: String, x: Float, y: Float): Int? {
    val offset = CardPainter().offsetAt(scene, PointF(x, y)) ?: return null
    val start = text.indexOf(scene.plan.body.run.text).coerceAtLeast(0)

    return if (scene.setting.words.placeholder) 0 else (start + offset).coerceAtMost(text.length)
}
