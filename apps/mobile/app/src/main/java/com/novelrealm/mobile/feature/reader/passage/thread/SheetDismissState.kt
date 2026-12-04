package com.novelrealm.mobile.feature.reader.passage.thread

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The share of the sheet's height to drag it down before letting go closes it. */
private const val DISMISS_HEIGHT_FRACTION = 0.18f

/** The distance that closes the sheet before its height is measured. */
private const val DEFAULT_DISMISS_DISTANCE_PX = 220f

/** A fling down faster than this closes the sheet whatever the distance. */
private const val DISMISS_VELOCITY_PX_PER_SECOND = 1800f

/** The resistance of the sheet to the scroll the thread could not consume. */
private const val OVERSCROLL_DRAG_FACTOR = 0.5f

private const val DOCK_DURATION_MILLIS = 220

/**
 * The drag that closes the sheet of a passage: the sheet follows the finger down, then closes past a threshold or on a
 * fast fling, or springs back into place.
 *
 * Once closing has started, every later gesture is ignored: the residual fling of the scroll would otherwise fight the
 * slide-out over the offset, and could freeze the sheet off screen, open but invisible.
 */
@Stable
internal class SheetDismissState(private val scope: CoroutineScope) {

    private val offset = Animatable(0f)

    private var sheetHeightPx = 0f

    var isClosing = false
        private set

    val offsetPx: Float
        get() = offset.value

    /** Docks the sheet at the top again, for a newly opened passage. */
    suspend fun dock() {
        offset.snapTo(0f)
        isClosing = false
    }

    fun measure(heightPx: Float) {
        sheetHeightPx = heightPx
    }

    fun dragBy(distance: Float) {
        if (!isClosing) scope.launch { offset.snapTo((offset.value + distance).coerceAtLeast(0f)) }
    }

    /** Moves an offset sheet back up by the upward [scroll] first, and returns the share of it consumed. */
    fun redock(scroll: Float): Float {
        val consumed = -minOf(-scroll, offset.value)
        scope.launch { offset.snapTo((offset.value + consumed).coerceAtLeast(0f)) }

        return consumed
    }

    fun pull(scroll: Float) {
        scope.launch { offset.snapTo(offset.value + scroll * OVERSCROLL_DRAG_FACTOR) }
    }

    /** Closes the sheet when the drag went far or fast enough, and docks it back otherwise. */
    suspend fun settle(velocity: Float, onDismiss: () -> Unit) {
        if (offset.value > dismissDistance() || velocity > DISMISS_VELOCITY_PX_PER_SECOND) {
            dismiss(onDismiss)
        } else {
            offset.animateTo(0f, tween(durationMillis = DOCK_DURATION_MILLIS))
        }
    }

    fun release(onDismiss: () -> Unit) {
        when {
            isClosing -> Unit
            offset.value > dismissDistance() -> dismiss(onDismiss)
            else -> cancelDrag()
        }
    }

    fun cancelDrag() {
        if (!isClosing) scope.launch { offset.animateTo(0f, tween(durationMillis = DOCK_DURATION_MILLIS)) }
    }

    /** The slide-out of the sheet is its enter-exit animation's: animating the offset too would make them fight. */
    private fun dismiss(onDismiss: () -> Unit) {
        isClosing = true
        onDismiss()
    }

    private fun dismissDistance(): Float =
        if (sheetHeightPx > 0f) sheetHeightPx * DISMISS_HEIGHT_FRACTION else DEFAULT_DISMISS_DISTANCE_PX
}

@Composable
internal fun rememberSheetDismissState(): SheetDismissState {
    val scope = rememberCoroutineScope()

    return remember(scope) { SheetDismissState(scope) }
}

/**
 * Lets the thread scroll normally and drags the sheet with what is left: pulling down once the thread is at its top
 * moves the sheet, and pushing up first docks the sheet before the thread scrolls again. In `available`, a positive
 * y is a gesture down. Only a drag of the finger pulls the sheet: the rest of a fling would make it jump.
 */
internal class SheetDismissConnection(
    private val sheet: SheetDismissState,
    private val onDismiss: () -> Unit,
) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = when {
        sheet.isClosing -> available
        available.y < 0f && sheet.offsetPx > 0f -> Offset(0f, sheet.redock(available.y))
        else -> Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = when {
        sheet.isClosing -> available
        available.y > 0f && source == NestedScrollSource.UserInput -> {
            sheet.pull(available.y)
            Offset(0f, available.y)
        }

        else -> Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity = when {
        sheet.isClosing -> available
        sheet.offsetPx > 0f -> {
            sheet.settle(available.y, onDismiss)
            available
        }

        else -> Velocity.Zero
    }
}

/** Measures the sheet, moves it by the drag offset, and drags it with the scroll the thread leaves. */
internal fun Modifier.dismissibleSheet(sheet: SheetDismissState, connection: NestedScrollConnection): Modifier = this
    .onGloballyPositioned { coordinates -> sheet.measure(coordinates.size.height.toFloat()) }
    .graphicsLayer { translationY = sheet.offsetPx }
    .nestedScroll(connection)

/** The header does not scroll, so nested scrolling never sees a drag on it: it drags the sheet directly. */
internal fun Modifier.sheetHandleDrag(sheet: SheetDismissState, onDismiss: () -> Unit): Modifier =
    pointerInput(sheet, onDismiss) {
        detectVerticalDragGestures(
            onVerticalDrag = { _, distance -> sheet.dragBy(distance) },
            onDragEnd = { sheet.release(onDismiss) },
            onDragCancel = sheet::cancelDrag,
        )
    }
