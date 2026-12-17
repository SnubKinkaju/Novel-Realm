// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.novelrealm.mobile.core.designsystem.color.NrColors
import com.novelrealm.mobile.core.designsystem.colorscheme.system.ThemePalette
import com.novelrealm.mobile.core.designsystem.colorscheme.system.themeColorScheme
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.systemMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape

@Composable
fun NovelRealmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: AccentPalette = AccentPalette.Default,
    motion: NrMotion = systemMotion(),
    content: @Composable NrAppearance.() -> Unit,
) {
    NovelRealmTheme(NrAppearance(darkTheme, accent, motion), content)
}

@Composable
fun NovelRealmTheme(appearance: NrAppearance, content: @Composable NrAppearance.() -> Unit) {
    val scheme = themeColorScheme(appearance)
    val custom = appearance.choice.theme != ThemePalette.DEFAULT || appearance.dark && appearance.choice.pureBlack
    val resolved = remember(appearance, scheme) { if (custom) appearance.resolved(scheme) else appearance }
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = appearance.motion.scheme,
        shapes = NrShape.material, typography = Typography) {
        resolved.content()
    }
}

internal fun NrAppearance.materialScheme() = with(NrColors(dark, accent)) {
    val defaults = if (dark) darkColorScheme() else lightColorScheme()

    val onAccent = if (dark) onAccentFill else onMedia
    defaults.copy(
        primary = accentInk, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = accentInk,
        secondary = accentInk, onSecondary = onAccent,
        secondaryContainer = accentSoft, onSecondaryContainer = accentInk,
        tertiary = accentInk, onTertiary = onAccent,
        tertiaryContainer = accentSoft, onTertiaryContainer = accentInk,
        background = canvas, onBackground = ink, surface = surface, onSurface = ink,
        surfaceVariant = surfaceSubtle, onSurfaceVariant = inkOnSubtle, outline = outlineStrong,
        outlineVariant = outline, surfaceTint = accentInk, surfaceDim = canvas, surfaceBright = surfaceRaised,
        surfaceContainerLowest = canvas, surfaceContainerLow = surface, surfaceContainer = surface,
        surfaceContainerHigh = surfaceRaised, surfaceContainerHighest = surfaceSubtle,
        inverseSurface = ink, inverseOnSurface = canvas, inversePrimary = if (dark) accent.inkLight else accent.light,
        error = dangerInk, onError = onDanger, errorContainer = dangerSurface, onErrorContainer = dangerInk,
        scrim = Color.Black,
    )
}

@Composable
fun NovelRealmWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
) {
    val colors = MaterialTheme.colorScheme

    Text(
        modifier = modifier,
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.onSurface)) { append("Novel") }
            withStyle(SpanStyle(color = colors.primary)) { append("Realm") }
        },
        style = style.copy(fontWeight = FontWeight.Bold),
    )
}
