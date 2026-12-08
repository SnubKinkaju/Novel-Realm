package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

val NovelBackgroundDark = NrSharedTokens.Dark.canvas
val NovelSurfaceDark = NrSharedTokens.Dark.surface
val NovelSurfaceVariantDark = NrSharedTokens.Dark.surfaceSubtle
val NovelSecondaryContainerDark = Color(0xFF2A2A31)
val NovelOnSurfaceVariantDark = NrSharedTokens.Dark.inkMuted
val NovelOutlineVariantDark = NrSharedTokens.Dark.outline
val NovelCommentSheetDark = Color(0xFF121214)

val NovelBackgroundLight = NrSharedTokens.Light.canvas
val NovelSurfaceLight = NrSharedTokens.Light.surface
val NovelSurfaceVariantLight = NrSharedTokens.Light.surfaceSubtle
val NovelOnSurfaceVariantLight = NrSharedTokens.Light.inkMuted
val NovelOutlineVariantLight = NrSharedTokens.Light.outline
val OnDark = NrSharedTokens.Dark.ink
val OnLight = NrSharedTokens.Light.ink

@Immutable
data class AccentPalette(
    val base: Color,
    val active: Color,
    val light: Color,
    val inkLight: Color,
    val container: Color,
    val softDark: Color,
) {
    constructor(base: Color, active: Color, light: Color, container: Color) : this(
        base, active, light, OnLight, container, light.copy(alpha = 0.16f).compositeOver(NovelSurfaceDark),
    )

    companion object {
        val Crimson get() = NrSharedTokens.Accents.crimson
        val Ember get() = NrSharedTokens.Accents.ember
        val Amber get() = NrSharedTokens.Accents.amber
        val Emerald get() = NrSharedTokens.Accents.emerald
        val Azure get() = NrSharedTokens.Accents.azure
        val Violet get() = NrSharedTokens.Accents.violet
        val Default get() = Crimson

        val names = listOf("crimson", "ember", "amber", "emerald", "azure", "violet")

        /** The palette of [name], null for a name that is none of the six. */
        fun find(name: String?): AccentPalette? = name?.takeIf { it in names }?.let(::named)

        fun named(name: String): AccentPalette = when (name) {
            "ember" -> Ember
            "amber" -> Amber
            "emerald" -> Emerald
            "azure" -> Azure
            "violet" -> Violet
            else -> Crimson
        }
    }
}
