package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private const val WORDMARK_FIRST_PART = "Novel"
private const val WORDMARK_SECOND_PART = "Realm"

/**
 * The neutrals of the brand with the accent the user chose. Dynamic colour is left out on purpose: the app keeps its
 * identity rather than the colours of the wallpaper.
 */
@Composable
fun NovelRealmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: AccentPalette = AccentPalette.Default,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkSchemeFor(accent) else lightSchemeFor(accent),
        typography = Typography,
        content = content,
    )
}

// Material 3 elevates a surface by blending `surfaceTint` into it, the primary colour by default: every elevated sheet,
// card or menu took the tint of the accent, and turned a dirty yellow with amber. A white tint lightens the dark
// surfaces without colouring them; the light ones are already white, and keep their relief from their shadow alone.
private fun darkSchemeFor(accent: AccentPalette): ColorScheme = with(accent) {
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

private fun lightSchemeFor(accent: AccentPalette): ColorScheme = with(accent) {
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

@Composable
fun NovelRealmWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    Text(
        modifier = modifier,
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) { append(WORDMARK_FIRST_PART) }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append(WORDMARK_SECOND_PART) }
        },
        style = style.copy(fontWeight = FontWeight.Bold),
    )
}
