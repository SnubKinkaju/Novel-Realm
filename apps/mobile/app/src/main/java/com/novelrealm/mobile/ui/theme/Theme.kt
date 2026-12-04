package com.novelrealm.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.novelrealm.mobile.data.local.AccentId
import com.novelrealm.mobile.data.local.ThemeMode

/**
 * The neutrals of the brand with the accent the user chose. Dynamic colour is left out on purpose: the app keeps its
 * identity rather than the colours of the wallpaper.
 */
@Composable
fun NovelRealmTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accent: AccentId = AccentId.DEFAULT,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) darkSchemeFor(accent) else lightSchemeFor(accent),
        typography = Typography,
        content = content,
    )
}

// Material 3 elevates a surface by blending `surfaceTint` into it, the primary colour by default: every elevated sheet,
// card or menu took the tint of the accent, and turned a dirty yellow with amber. A white tint lightens the dark
// surfaces without colouring them; the light ones are already white, and keep their relief from their shadow alone.
private fun darkSchemeFor(accent: AccentId): ColorScheme = with(accent.palette) {
    darkColorScheme(
        primary = light,
        onPrimary = NovelSurfaceDark,
        primaryContainer = active,
        onPrimaryContainer = Color.White,
        secondary = base,
        onSecondary = Color.White,
        secondaryContainer = NovelSecondaryContainerDark,
        onSecondaryContainer = OnDark,
        tertiary = light,
        background = NovelBackgroundDark,
        onBackground = OnDark,
        surface = NovelSurfaceDark,
        onSurface = OnDark,
        surfaceVariant = NovelSurfaceVariantDark,
        onSurfaceVariant = NovelOnSurfaceVariantDark,
        outlineVariant = NovelOutlineVariantDark,
        surfaceTint = Color.White,
    )
}

private fun lightSchemeFor(accent: AccentId): ColorScheme = with(accent.palette) {
    lightColorScheme(
        primary = base,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = active,
        secondary = active,
        onSecondary = Color.White,
        secondaryContainer = container,
        onSecondaryContainer = active,
        tertiary = active,
        background = NovelBackgroundLight,
        onBackground = OnLight,
        surface = NovelSurfaceLight,
        onSurface = OnLight,
        surfaceVariant = NovelSurfaceVariantLight,
        onSurfaceVariant = NovelOnSurfaceVariantLight,
        outlineVariant = NovelOutlineVariantLight,
        surfaceTint = NovelSurfaceLight,
    )
}
