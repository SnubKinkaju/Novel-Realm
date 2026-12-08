package com.novelrealm.mobile.core.designsystem.seedtheme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.novelrealm.mobile.core.designsystem.colorscheme.system.pureBlack
import com.novelrealm.mobile.core.designsystem.theme.materialDark
import com.novelrealm.mobile.core.designsystem.tonal.seedColorScheme

/**
 * Draws [content] in the Material 3 scheme of [seed], light or dark as the page around it, pure black kept when the
 * app draws on black; without a seed, in the page's own colours. The scheme is built once per seed and mode.
 */
@Composable
fun SeedTheme(seed: Int?, content: @Composable () -> Unit) {
    val dark = materialDark()
    val black = dark && MaterialTheme.colorScheme.background == Color.Black
    val scheme = remember(seed, dark, black) {
        seed?.let { seedColorScheme(it, dark) }?.let { if (black) it.pureBlack(dynamic = false) else it }
    }

    MaterialTheme(colorScheme = scheme ?: MaterialTheme.colorScheme, shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography, content = content)
}
