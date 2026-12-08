package com.novelrealm.mobile.core.designsystem.tonal

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SeedSchemeTest {
    private val seeds = listOf(0xFFE11D48, 0xFF2563EB, 0xFFFACC15, 0xFF16A34A, 0xFF7C3AED, 0xFF0891B2, 0xFF8D6E63,
        0xFFFF00FF, 0xFF00FF00, 0xFF0000FF).map { it.toInt() }

    @Test
    fun everyTextRoleKeepsItsContrastWithItsSurfaceInLightAndDark() {
        seeds.forEach { seed ->
            listOf(false, true).forEach { dark ->
                val scheme = seedColorScheme(seed, dark)
                val label = "seed ${Integer.toHexString(seed)} dark=$dark"

                pairsOf(scheme).forEach { (name, pair, minimum) ->
                    val ratio = contrastOf(pair.first.toArgb(), pair.second.toArgb())
                    assertTrue("$label $name $ratio", ratio >= minimum)
                }
            }
        }
    }

    @Test
    fun thePrimaryKeepsTheHueOfTheSeed() {
        seeds.forEach { seed ->
            val primary = labOf(seedColorScheme(seed, dark = false).primary.toArgb())
            val turn = abs(primary.hue - labOf(seed).hue).let { minOf(it, 360 - it) }

            assertTrue("seed ${Integer.toHexString(seed)} turned $turn", turn < 12)
        }
    }

    @Test
    fun aToneIsTheLightnessOfItsColourWhateverTheChroma() {
        val palette = TonalPalette(hue = 140.0, chroma = 120.0)

        listOf(10, 40, 80, 90).forEach { tone ->
            assertEquals(tone.toDouble(), labOf(palette.tone(tone)).l, 0.6)
        }

        assertEquals(Color.White.toArgb(), palette.tone(100))
        assertEquals(Color.Black.toArgb(), palette.tone(0))
    }

    private fun pairsOf(scheme: ColorScheme) = listOf(
        Triple("onPrimary", scheme.onPrimary to scheme.primary, 4.5),
        Triple("onPrimaryContainer", scheme.onPrimaryContainer to scheme.primaryContainer, 4.5),
        Triple("onSecondaryContainer", scheme.onSecondaryContainer to scheme.secondaryContainer, 4.5),
        Triple("onTertiary", scheme.onTertiary to scheme.tertiary, 4.5),
        Triple("onSurface", scheme.onSurface to scheme.surface, 7.0),
        Triple("onSurfaceVariant", scheme.onSurfaceVariant to scheme.surfaceVariant, 4.5),
        Triple("primaryOnBackground", scheme.primary to scheme.background, 4.5),
    )
}
