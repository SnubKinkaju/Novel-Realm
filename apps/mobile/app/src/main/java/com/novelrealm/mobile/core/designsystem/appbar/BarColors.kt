// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.appbar

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse

/**
 * The colour of the page the bars sit on. Mihon paints its top bar and its tab rows in `surface`, which its themes make
 * equal to the page's `background`; ours keep a darker page, so the scaffold hands its own colour down to the bars.
 */
internal val LocalPageColor = staticCompositionLocalOf { Color.Unspecified }

/** The status bar strip of a frame, which takes the colour its top bar paints, as Mihon's bar reaches under it. */
internal val LocalStatusBarTint = staticCompositionLocalOf<StatusBarTint?> { null }

@Stable
internal class StatusBarTint {
    var color by mutableStateOf(Color.Unspecified)
        private set

    private var owner: Any? = null

    fun paint(color: Color, by: Any) {
        owner = by

        this.color = color
    }

    fun release(by: Any) {
        if (owner !== by) return

        owner = null
        color = Color.Unspecified
    }
}

/** The resting colour of the chrome at the top of a page: its top bar, its tab rows and the rows of chips under it. */
@Composable
@ReadOnlyComposable
fun pageChromeColor(): Color = LocalPageColor.current.takeOrElse { MaterialTheme.colorScheme.surface }
