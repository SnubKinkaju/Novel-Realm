package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.ui.graphics.Color

val NovelBackgroundDark = Color(0xFF0A0A0C)
val NovelSurfaceDark = Color(0xFF17171B)
val NovelSurfaceVariantDark = Color(0xFF232329)
val NovelSecondaryContainerDark = Color(0xFF2A2A31)
val NovelOnSurfaceVariantDark = Color(0xFFA1A1AA)
val NovelOutlineVariantDark = Color(0xFF3F3F46)

// A cold neutral grey, deeper than the slightly warm NovelSurfaceDark, so that the discussion reads as its own surface
// laid over the reading.
val NovelCommentSheetDark = Color(0xFF121214)

val NovelBackgroundLight = Color(0xFFFAFAFA)
val NovelSurfaceLight = Color(0xFFFFFFFF)
val NovelSurfaceVariantLight = Color(0xFFF4F4F5)
val NovelOnSurfaceVariantLight = Color(0xFF71717A)
val NovelOutlineVariantLight = Color(0xFFE4E4E7)

val OnDark = Color(0xFFF4F4F5)
val OnLight = Color(0xFF0A0A0C)

/**
 * The shades of an accent that Material needs, on the Tailwind scale of the web client so that both render the same
 * colour: [base] is shade 500, [active] shade 600, [light] shade 400, readable on a dark background, and [container] a
 * pastel for chips and badges.
 */
data class AccentPalette(
    val base: Color,
    val active: Color,
    val light: Color,
    val container: Color,
) {
    companion object {
        val Crimson = AccentPalette(
            base = Color(0xFFF43F5E), active = Color(0xFFE11D48),
            light = Color(0xFFFB7185), container = Color(0xFFFFD9DE),
        )

        val Ember = AccentPalette(
            base = Color(0xFFF97316), active = Color(0xFFEA580C),
            light = Color(0xFFFB923C), container = Color(0xFFFFE0C7),
        )

        val Amber = AccentPalette(
            base = Color(0xFFF59E0B), active = Color(0xFFD97706),
            light = Color(0xFFFBBF24), container = Color(0xFFFCEBC4),
        )

        val Emerald = AccentPalette(
            base = Color(0xFF10B981), active = Color(0xFF059669),
            light = Color(0xFF34D399), container = Color(0xFFC9F2E2),
        )

        val Azure = AccentPalette(
            base = Color(0xFF3B82F6), active = Color(0xFF2563EB),
            light = Color(0xFF60A5FA), container = Color(0xFFD4E3FF),
        )

        val Violet = AccentPalette(
            base = Color(0xFF8B5CF6), active = Color(0xFF7C3AED),
            light = Color(0xFFA78BFA), container = Color(0xFFE6DCFD),
        )

        val Default = Crimson

        // Keyed by the accent names the preferences store, which are those of the web client: the design system
        // knows the brand's accents by name, not the preference that picks one.
        private val byName = mapOf(
            "crimson" to Crimson,
            "ember" to Ember,
            "amber" to Amber,
            "emerald" to Emerald,
            "azure" to Azure,
            "violet" to Violet,
        )

        /** The accent of that name, or [Default] for a name the design system does not know. */
        fun named(name: String): AccentPalette = byName[name] ?: Default
    }
}
