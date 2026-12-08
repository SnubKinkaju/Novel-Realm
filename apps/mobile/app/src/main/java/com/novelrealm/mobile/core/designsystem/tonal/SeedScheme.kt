package com.novelrealm.mobile.core.designsystem.tonal

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private const val PRIMARY_MIN_CHROMA = 40.0
private const val SECONDARY_CHROMA = 18.0
private const val TERTIARY_CHROMA = 28.0
private const val TERTIARY_TURN = 60.0
private const val NEUTRAL_CHROMA = 5.0
private const val NEUTRAL_VARIANT_CHROMA = 9.0
private const val FULL_TURN = 360.0

/** The five palettes of a Material 3 scheme, drawn from one seed colour as the tonal-spot style does. */
class SeedPalettes(seed: Int) {
    private val lab = labOf(seed)
    val primary = TonalPalette(lab.hue, maxOf(lab.chroma, PRIMARY_MIN_CHROMA))
    val secondary = TonalPalette(lab.hue, SECONDARY_CHROMA)
    val tertiary = TonalPalette((lab.hue + TERTIARY_TURN) % FULL_TURN, TERTIARY_CHROMA)
    val neutral = TonalPalette(lab.hue, NEUTRAL_CHROMA)
    val neutralVariant = TonalPalette(lab.hue, NEUTRAL_VARIANT_CHROMA)
}

/** Picks the tone of a role: its light one, or its dark one. */
private class Tones(private val dark: Boolean) {
    fun TonalPalette.at(light: Int, dark: Int): Color = Color(tone(if (this@Tones.dark) dark else light))
}

/**
 * The full Material 3 scheme of [seed], at the tones of the specification: a text role and the surface it sits on
 * are at least 4.5:1 apart, the body text 7:1. The error roles stay those of Material.
 */
fun seedColorScheme(seed: Int, dark: Boolean): ColorScheme {
    val palettes = SeedPalettes(seed)
    val base = if (dark) darkColorScheme() else lightColorScheme()

    return with(Tones(dark)) {
        with(palettes) {
            base.copy(
                primary = primary.at(light = 40, dark = 80), onPrimary = primary.at(light = 100, dark = 20),
                primaryContainer = primary.at(light = 90, dark = 30),
                onPrimaryContainer = primary.at(light = 10, dark = 90),
                inversePrimary = primary.at(light = 80, dark = 40), surfaceTint = primary.at(light = 40, dark = 80),
                secondary = secondary.at(light = 40, dark = 80), onSecondary = secondary.at(light = 100, dark = 20),
                secondaryContainer = secondary.at(light = 90, dark = 30),
                onSecondaryContainer = secondary.at(light = 10, dark = 90),
                tertiary = tertiary.at(light = 40, dark = 80), onTertiary = tertiary.at(light = 100, dark = 20),
                tertiaryContainer = tertiary.at(light = 90, dark = 30),
                onTertiaryContainer = tertiary.at(light = 10, dark = 90),
                background = neutral.at(light = 98, dark = 6), onBackground = neutral.at(light = 10, dark = 90),
                surface = neutral.at(light = 98, dark = 6), onSurface = neutral.at(light = 10, dark = 90),
                surfaceVariant = neutralVariant.at(light = 90, dark = 30),
                onSurfaceVariant = neutralVariant.at(light = 30, dark = 80),
                outline = neutralVariant.at(light = 50, dark = 60),
                outlineVariant = neutralVariant.at(light = 80, dark = 30),
                inverseSurface = neutral.at(light = 20, dark = 90),
                inverseOnSurface = neutral.at(light = 95, dark = 20),
                surfaceDim = neutral.at(light = 87, dark = 6), surfaceBright = neutral.at(light = 98, dark = 24),
                surfaceContainerLowest = neutral.at(light = 100, dark = 4),
                surfaceContainerLow = neutral.at(light = 96, dark = 10),
                surfaceContainer = neutral.at(light = 94, dark = 12),
                surfaceContainerHigh = neutral.at(light = 92, dark = 17),
                surfaceContainerHighest = neutral.at(light = 90, dark = 22),
            )
        }
    }
}
