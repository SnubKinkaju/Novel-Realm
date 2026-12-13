package com.novelrealm.mobile.core.designsystem.focusmenu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialColors
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec

private const val CLOSED_SCALE = 0.8f
private const val LIFTED_SCALE = 0.02f
private const val TALLEST_COPY = 0.4f

/** The card of actions spans two to three cells of the grid, as wide as its longest label within them. */
private const val CARD_MIN_CELLS = 2
private const val CARD_MAX_CELLS = 3

/**
 * The actions a long press offers on an item, under an optional [header] such as the time a message was sent, and the
 * [accessory] that floats above the lifted item, such as quick reactions.
 */
data class NrFocusMenuSpec(val expanded: Boolean, val actions: List<NrMenuItemSpec>, val header: String? = null,
    val accessory: (@Composable () -> Unit)? = null)

/** Where the lifted item sits in the window, and the room the bars leave around it. */
private data class FocusFrame(val bounds: Rect, val top: Int, val bottom: Int, val gap: Int, val edge: Int)

/** What the overlay shows: the menu, how it closes, and the item it lifts a copy of. */
private data class FocusContent(val spec: NrFocusMenuSpec, val dismiss: () -> Unit,
    val target: @Composable () -> Unit)

/**
 * The long press of a chat: the screen dims, a copy of [target] lifts where it was, the spec's accessory floats above
 * it and the menu under it, both on the copy's side of the window and never under the finger. The caller opens it from
 * a long click and also exposes each action to accessibility services on [target].
 */
@Composable
fun NrFocusMenu(spec: NrFocusMenuSpec, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    target: @Composable () -> Unit) {
    val haptics = rememberNrHaptics()
    val motion = materialAppearance().motion
    val progress = remember { Animatable(0f) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(spec.expanded) {
        if (spec.expanded) {
            shown = true
            haptics.longPress()
            progress.animateTo(1f, openingSpec(motion))
        } else if (shown) {
            progress.animateTo(0f, motion.effect(Duration.exit))
            shown = false
        }
    }

    Box(modifier.onGloballyPositioned { bounds = it.boundsInWindow() }.alpha(if (shown) 0f else 1f)) { target() }

    val at = bounds

    if (shown && at != null) {
        val density = LocalDensity.current
        val frame = FocusFrame(at, WindowInsets.statusBars.getTop(density),
            WindowInsets.navigationBars.getBottom(density), with(density) { NrSpace.sm.roundToPx() },
            with(density) { NrSpace.lg.roundToPx() })

        FocusOverlay(frame, progress, FocusContent(spec, onDismiss, target))
    }
}

private fun openingSpec(motion: NrMotion): AnimationSpec<Float> = when (motion) {
    NrMotion.Full -> motion.controlSpring()
    NrMotion.Reduced -> tween(Duration.fast)
    NrMotion.Instant -> snap()
}

@Composable
private fun FocusOverlay(frame: FocusFrame, progress: Animatable<Float, *>, content: FocusContent) {
    val actionsTitle = stringResource(R.string.kit_menu_actions_title)

    val (spec, dismiss, target) = content
    val scale = materialAppearance().motion == NrMotion.Full
    val grow = Modifier.graphicsLayer {
        val shown = progress.value
        alpha = shown.coerceIn(0f, 1f)

        if (scale) {
            scaleX = CLOSED_SCALE + (1 - CLOSED_SCALE) * shown
            scaleY = scaleX
        }
    }

    Dialog(dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ClearWindowDim()
        Box(Modifier.fillMaxSize().semantics { paneTitle = spec.header ?: actionsTitle }) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(materialColors().scrim)
                .clickable(remember { MutableInteractionSource() }, null,
                    onClickLabel = stringResource(R.string.common_close), onClick = dismiss))
            FocusLayout(frame) {
                LiftedCopy(frame, progress, scale, target)
                Box(grow) { spec.accessory?.invoke() }
                Box(grow) { FocusCard(spec, dismiss) }
            }
        }
    }
}

/** The dialog window only carries the overlay: the scrim fades in with it instead of the platform's dim. */
@Composable
private fun ClearWindowDim() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window

    SideEffect(window) {
        window?.setDimAmount(0f)
        window?.setWindowAnimations(0)
    }
}

@Composable
private fun LiftedCopy(frame: FocusFrame, progress: Animatable<Float, *>, scale: Boolean,
    target: @Composable () -> Unit) {
    val density = LocalDensity.current
    val width = with(density) { frame.bounds.width.toDp() }

    Box(Modifier.width(width).clearAndSetSemantics {}.graphicsLayer {
        if (scale) {
            scaleX = 1 + LIFTED_SCALE * progress.value.coerceIn(0f, 1f)
            scaleY = scaleX
        }
    }.clipToBounds().pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }) {
        Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) { target() }
    }
}

/** Places the copy at its bounds, the accessory above and the card below, shifted together to fit the window. */
@Composable
private fun FocusLayout(frame: FocusFrame, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxSize()) { measurables, constraints ->
        val window = constraints.maxHeight
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val copy = measurables[0].measure(Constraints(maxWidth = frame.bounds.width.toInt(),
            maxHeight = (window * TALLEST_COPY).toInt()))
        val bar = measurables[1].measure(loose)
        val card = measurables[2].measure(loose)
        val above = if (bar.height > 0) bar.height + frame.gap else 0
        val top = frame.bounds.top.toInt()
        val shift = fitShift(top - above, top + copy.height + frame.gap + card.height,
            frame.top + frame.gap, window - frame.bottom - frame.gap)
        val end = frame.bounds.center.x > constraints.maxWidth / 2

        layout(constraints.maxWidth, window) {
            copy.place(frame.bounds.left.toInt(), top + shift)
            bar.place(sideX(frame, end, bar.width, constraints.maxWidth), top + shift - above)
            card.place(sideX(frame, end, card.width, constraints.maxWidth), top + shift + copy.height + frame.gap)
        }
    }
}

/** How far a block from [start] to [end] must move to sit between [min] and [max]; the top wins when it cannot. */
internal fun fitShift(start: Int, end: Int, min: Int, max: Int): Int = when {
    start < min -> min - start
    end > max -> (max - end).coerceAtLeast(min - start)
    else -> 0
}

private fun sideX(frame: FocusFrame, end: Boolean, width: Int, window: Int): Int {
    val wanted = if (end) frame.bounds.right.toInt() - width else frame.bounds.left.toInt()

    return wanted.coerceIn(frame.edge, (window - frame.edge - width).coerceAtLeast(frame.edge))
}

@Composable
private fun FocusCard(spec: NrFocusMenuSpec, dismiss: () -> Unit) {
    Surface(Modifier.widthIn(NrSize.gridMin * CARD_MIN_CELLS, NrSize.gridMin * CARD_MAX_CELLS), NrShape.large,
        MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = NrElevation.menu) {
        Column(Modifier.width(IntrinsicSize.Max)) {
            spec.header?.let {
                Text(it, Modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
                    MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }

            spec.actions.forEach { action ->
                FocusAction(action) {
                    dismiss()
                    action.onClick()
                }
            }
        }
    }
}

@Composable
private fun FocusAction(action: NrMenuItemSpec, pick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (action.destructive) colors.error else colors.onSurface

    Row(Modifier.fillMaxWidth().heightIn(min = NrSize.touch).clickable(enabled = action.enabled, onClick = pick)
        .padding(horizontal = NrSpace.lg).alpha(if (action.enabled) 1f else Opacity.disabledInk),
        verticalAlignment = Alignment.CenterVertically) {
        action.icon?.let { Icon(it, null, Modifier.size(NrSize.iconInline), tint = ink) }
        Spacer(Modifier.width(NrSpace.md))
        Text(action.label, color = ink, style = MaterialTheme.typography.bodyLarge)
    }
}

