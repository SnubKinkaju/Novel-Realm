// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.color

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

private const val DARK_SURFACE_SHIFT = 0.05f
private const val LIGHT_SURFACE_SHIFT = 0.02f
private const val HSL_LENGTH = 3
private const val LIGHTNESS = 2
private const val HALF = 0.5f

/** Mihon's list panel on a tablet: the surface a little darker in the dark, a little lighter in the light. */
@Composable
fun paneColor(): Color {
    val surface = MaterialTheme.colorScheme.surface

    return remember(surface) {
        val hsl = FloatArray(HSL_LENGTH)
        ColorUtils.colorToHSL(surface.toArgb(), hsl)

        val dark = surface.luminance() < HALF
        hsl[LIGHTNESS] = (hsl[LIGHTNESS] + if (dark) -DARK_SURFACE_SHIFT else LIGHT_SURFACE_SHIFT).coerceIn(0f, 1f)
        Color.hsl(hsl[0], hsl[1], hsl[LIGHTNESS])
    }
}
