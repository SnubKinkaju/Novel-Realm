package com.novelrealm.mobile.core.designsystem.lift

import android.graphics.Color
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.sheet.DialogSystemBars
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import kotlin.math.roundToInt

/** How much the screen behind a lifted element blurs, where the device blurs across windows. */
private val BlurRadius = 24.dp

/** The actions of the lifted element's menu, as the long-press menu of a comment lists them, and its name. */
data class NrLiftMenuSpec(val actions: List<NrMenuItemSpec>, val title: String)

/**
 * The lifted preview of Instagram, Threads and iOS: the element a long press lifted grows over the dimmed, blurred
 * screen, with its menu under it, or above it when there is no room under. The menu is the card of the comment's
 * long-press menu, so the two feel like one family. A tap outside or Back puts the element back.
 */
@Composable
fun NrLiftMenu(state: NrLiftState, menu: NrLiftMenuSpec, preview: @Composable () -> Unit) =
    materialAppearance().NrLiftMenu(state, menu, preview)

@Composable
fun NrAppearance.NrLiftMenu(state: NrLiftState, menu: NrLiftMenuSpec, preview: @Composable () -> Unit) {
    val lift = state.lifted ?: return
    val safe = safeArea()
    val appearance = this

    Dialog(state::dismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val blurred = liftWindow(state)

        DialogSystemBars(dark = true, navigationColor = null)
        appearance.LiftScene(LiftSceneSpec(state, lift, menu, safe, blurred), preview)
    }
}

/** The screen clear of the system bars and of the display cut-out, with a margin, in pixels of the window. */
@Composable
private fun safeArea(): Rect {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val size = LocalWindowInfo.current.containerSize
    val margin = with(density) { NrSpace.lg.toPx() }

    return Rect(insets.getLeft(density, direction) + margin, insets.getTop(density) + margin,
        size.width - insets.getRight(density, direction) - margin, size.height - insets.getBottom(density) - margin)
}

/**
 * Spreads the dialog over the whole screen without the platform's dim and animation, which the scene draws itself,
 * and blurs what is behind it as the element rises, where the device can. Says whether it blurs.
 */
@Composable
private fun liftWindow(state: NrLiftState): Boolean {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return false
    val blurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && window.windowManager.isCrossWindowBlurEnabled
    val radius = with(LocalDensity.current) { BlurRadius.toPx() }

    DisposableEffect(window) {
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setWindowAnimations(0)
        window.clearBars()
        onDispose {}
    }

    if (blurs && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        LaunchedEffect(window) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            snapshotFlow { if (state.closing) 0 else radius.roundToInt() }.collect { window.blurBehind(it) }
        }
    }

    return blurs
}

/**
 * The dialog covers the whole screen and draws the backgrounds of the system bars, transparent, which the system would
 * otherwise paint black; its pixels are then those of the screen behind, where the element was lifted from.
 */
@Suppress("DEPRECATION")
private fun Window.clearBars() {
    addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
    addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    statusBarColor = Color.TRANSPARENT
    navigationBarColor = Color.TRANSPARENT

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        isStatusBarContrastEnforced = false
        isNavigationBarContrastEnforced = false
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Window.blurBehind(radius: Int) {
    attributes = attributes.apply { blurBehindRadius = radius }
}
