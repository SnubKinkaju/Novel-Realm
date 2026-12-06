package com.novelrealm.mobile.core.designsystem.surface

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Light icons on the status and navigation bars while a screen that is always dark shows, and the app's own icons
 * back once none does. The dark screens are counted: one opened from another enters before the first one leaves, and
 * the first restoring what it found would put dark icons over the second.
 */
@Composable
fun NrDarkSystemBars() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current

    DisposableEffect(window, view) {
        val bars = WindowCompat.getInsetsController(window, view)
        DarkScreens.enter(bars)

        onDispose { DarkScreens.leave(bars) }
    }
}

/** The dark screens on screen, and the icons the bars had before the first of them; touched on the main thread only. */
private object DarkScreens {
    private var count = 0
    private var lightStatus = true
    private var lightNavigation = true

    fun enter(bars: WindowInsetsControllerCompat) {
        if (count == 0) {
            lightStatus = bars.isAppearanceLightStatusBars
            lightNavigation = bars.isAppearanceLightNavigationBars
        }

        count++
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
    }

    fun leave(bars: WindowInsetsControllerCompat) {
        count = (count - 1).coerceAtLeast(0)

        if (count > 0) return

        bars.isAppearanceLightStatusBars = lightStatus
        bars.isAppearanceLightNavigationBars = lightNavigation
    }
}
