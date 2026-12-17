package com.novelrealm.mobile.core.designsystem.button

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity

private const val MINIMUM_TEXT_CONTRAST = 4.5f
private const val LUMINANCE_OFFSET = 0.05f

internal data class ButtonPalette(val fill: Color, val label: Color)

internal fun ColorScheme.buttonPalette(kind: NrButtonKind): ButtonPalette {
    val colors = when (kind) {
        NrButtonKind.Primary -> ButtonPalette(primary, onPrimary)
        NrButtonKind.Secondary -> ButtonPalette(Color.Transparent, onSurface)
        NrButtonKind.Tonal -> ButtonPalette(secondaryContainer, onSecondaryContainer)
        NrButtonKind.Text -> ButtonPalette(Color.Transparent, onPrimaryContainer)
        NrButtonKind.Destructive -> ButtonPalette(error, onError)
        NrButtonKind.DestructiveText -> ButtonPalette(Color.Transparent, error)
    }

    return readableButton(colors, kind == NrButtonKind.Primary)
}

internal fun ColorScheme.dangerIconPalette() = readableButton(ButtonPalette(errorContainer, onErrorContainer), false)

private fun ColorScheme.readableButton(colors: ButtonPalette, filledPrimary: Boolean): ButtonPalette {
    val fill = colors.fill.compositeOver(surfaceVariant)
    val pressed = colors.label.copy(alpha = Opacity.pressed).compositeOver(fill)

    if (legible(colors.label, pressed)) return colors

    return if (filledPrimary) {
        val awayFromLabel = if (colors.label.luminance() > fill.luminance()) Color.Black else Color.White
        colors.copy(fill = awayFromLabel.copy(alpha = Opacity.pressed).compositeOver(colors.fill))
    } else {
        colors.copy(label = onSurface.copy(alpha = Opacity.pressed).compositeOver(colors.label))
    }
}

private fun legible(foreground: Color, background: Color): Boolean {
    val ink = foreground.luminance()
    val fill = background.luminance()

    return (maxOf(ink, fill) + LUMINANCE_OFFSET) >= MINIMUM_TEXT_CONTRAST * (minOf(ink, fill) + LUMINANCE_OFFSET)
}
