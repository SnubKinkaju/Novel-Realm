package com.novelrealm.mobile.core.designsystem.lift

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.novelrealm.mobile.core.designsystem.elevation.NrElevation
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.menu.NrMenuPanel
import com.novelrealm.mobile.core.designsystem.menu.NrMenuRow
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * How long the element waits for its copy's window to show before it rises anyway; it rises from its place once the
 * copy covers it, so that no frame of the rise is lost while the window opens.
 */
private const val COVER_WAIT_MILLIS = 250L

/** The menu unfolds from the middle of its edge nearest the element. */
private const val MENU_PIVOT_X = 0.5f

/** The widths of the menu, those of the comment's long-press menu. */
private val MenuMinWidth = 192.dp
private val MenuMaxWidth = 288.dp

internal data class LiftSceneSpec(
    val state: NrLiftState,
    val lift: NrLift,
    val menu: NrLiftMenuSpec,
    val safe: Rect,
    val blurred: Boolean,
)

/**
 * How far the lifted element has risen, and how it shows it: on full motion it travels from its place and back; when
 * an action was picked, or with reduced motion, it fades where it is instead.
 */
private class LiftProgress(
    private val rise: Animatable<Float, *>,
    private val motion: NrMotion,
    private val state: NrLiftState,
) {
    private val travels: Boolean get() = motion == NrMotion.Full && (state.returning || !state.closing)

    val fade: Float get() = rise.value.coerceIn(0f, 1f)

    val travel: Float get() = if (travels) rise.value else 1f

    val alpha: Float get() = if (travels) 1f else fade
}

/**
 * The element rises from its place to its lifted one on the spring of a selection, and goes back on close. The scrim
 * is lighter where the screen behind blurs.
 */
@Composable
internal fun NrAppearance.LiftScene(spec: LiftSceneSpec, preview: @Composable () -> Unit) {
    val state = spec.state
    val motion = this.motion
    val rise = remember { Animatable(if (motion == NrMotion.Instant) 1f else 0f) }
    val progress = remember(rise, motion, state) { LiftProgress(rise, motion, state) }
    val scrim = if (spec.blurred) NrSharedTokens.Opacity.scrim else NrSharedTokens.Opacity.overlay

    LaunchedEffect(state.closing) {
        if (state.closing) {
            rise.animateTo(0f, motion.effect(Duration.exit))
            state.settle()
        } else {
            withTimeoutOrNull(COVER_WAIT_MILLIS) { snapshotFlow { state.covered }.first { it } }
            rise.animateTo(1f, if (motion == NrMotion.Full) motion.selectionSpring() else motion.effect())
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.fade }
            .background(Color.Black.copy(alpha = scrim)).pointerInput(state) { detectTapGestures { state.dismiss() } })
        LiftLayout(spec, progress, preview)
    }
}

/** Places the lifted element and its menu where [placeLift] says, the element travelling there from its place. */
@Composable
private fun NrAppearance.LiftLayout(spec: LiftSceneSpec, progress: LiftProgress, preview: @Composable () -> Unit) {
    var below by remember { mutableStateOf(true) }
    val appearance = this
    val origin = spec.lift.origin
    val card: @Composable () -> Unit = {
        Box(Modifier.pointerInput(spec.state) { detectTapGestures { spec.state.dismiss() } }.drawWithContent {
            drawContent()
            spec.state.cover()
        }) { preview() }
    }
    val actions: @Composable () -> Unit = {
        Box(Modifier.graphicsLayer { alpha = progress.fade }) { appearance.LiftActions(spec, below) }
    }

    Layout(listOf(card, actions), Modifier.fillMaxSize()) { (cards, menus), constraints ->
        val gap = NrSpace.sm.toPx()
        val menu = menus.first().measure(Constraints(maxWidth = spec.safe.width.roundToInt().coerceAtLeast(0)))
        val placement = placeLift(LiftFrame(origin, spec.safe, Size(menu.width.toFloat(), menu.height.toFloat()), gap))
        val target = placement.card
        val lifted = cards.first().measure(Constraints.fixed(target.width.roundToInt(), target.height.roundToInt()))
        val elevation = NrElevation.modal.toPx()

        if (placement.menuBelow != below) below = placement.menuBelow

        layout(constraints.maxWidth, constraints.maxHeight) {
            lifted.placeWithLayer(target.left.roundToInt(), target.top.roundToInt()) {
                val travel = progress.travel
                val scale = lerp(origin.width / target.width.coerceAtLeast(1f), 1f, travel)

                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = scale
                scaleY = scale
                translationX = lerp(origin.left - target.left, 0f, travel)
                translationY = lerp(origin.top - target.top, 0f, travel)
                alpha = progress.alpha
                shadowElevation = elevation * progress.fade
                shape = LiftShape(liftClip(spec.lift, target.size, travel))
                clip = true
            }

            menu.place(placement.menu.left.roundToInt(), placement.menu.top.roundToInt())
        }
    }
}

/** The rounded card of the kit, cut to [clip]: the part of the element its place shows while it travels home. */
private class LiftShape(private val clip: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = NrShape.medium.topStart.toPx(size, density)

        return Outline.Rounded(RoundRect(clip, CornerRadius(radius)))
    }
}

/**
 * The actions on the card of the comment's menu. The row under the finger that lifted the element lights up with a
 * tick, and lifting the finger there picks it; a tap picks a row as in any menu.
 */
@Composable
private fun NrAppearance.LiftActions(spec: LiftSceneSpec, below: Boolean) {
    val state = spec.state
    val actions = spec.menu.actions
    val rows = remember { mutableStateMapOf<Int, Rect>() }
    val haptics = rememberNrHaptics()

    SideEffect {
        state.onRelease = { index ->
            actions.getOrNull(index)?.takeIf { it.enabled }?.let { action ->
                state.pick()
                action.onClick()
            }
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.finger?.let { finger -> rows.entries.firstOrNull { finger in it.value }?.key } }
            .collect { index ->
                val usable = index?.takeIf { actions.getOrNull(it)?.enabled == true }

                if (usable != null && usable != state.hovered) haptics.tick()
                state.hovered = usable
            }
    }

    NrMenuPanel(origin = TransformOrigin(MENU_PIVOT_X, if (below) 0f else 1f)) {
        Column(Modifier.widthIn(MenuMinWidth, MenuMaxWidth).semantics { paneTitle = spec.menu.title }
            .padding(vertical = NrSpace.xs)) {
            actions.forEachIndexed { index, action ->
                NrMenuRow(action, state::pick, Modifier.onGloballyPositioned { rows[index] = it.boundsInWindow() },
                    highlighted = state.hovered == index)
            }
        }
    }
}
