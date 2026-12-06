// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.colorscheme.system

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

internal interface BaseColorScheme {
    val darkScheme: ColorScheme
    val lightScheme: ColorScheme
}

private val BlackContainer = Color(0xFF0C0C0C)
private val BlackContainerHigh = Color(0xFF131313)
private val BlackContainerHighest = Color(0xFF1B1B1B)

internal fun ColorScheme.pureBlack(dynamic: Boolean): ColorScheme {
    val black = copy(background = Color.Black, onBackground = Color.White,
        surface = Color.Black, onSurface = Color.White)

    if (dynamic) return black

    return black.copy(
        surfaceVariant = BlackContainer,
        surfaceContainerLowest = BlackContainer, surfaceContainerLow = BlackContainer,
        surfaceContainer = BlackContainer,
        surfaceContainerHigh = BlackContainerHigh, surfaceContainerHighest = BlackContainerHighest,
    )
}
