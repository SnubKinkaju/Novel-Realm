// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.color

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Dark
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Light
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity

@Immutable
class NrColors(dark: Boolean, accent: AccentPalette, scheme: ColorScheme? = null) {
    val canvas = scheme?.background ?: if (dark) Dark.canvas else Light.canvas
    val surface = scheme?.surface ?: if (dark) Dark.surface else Light.surface
    val surfaceSubtle = scheme?.surfaceVariant ?: if (dark) Dark.surfaceSubtle else Light.surfaceSubtle
    val surfaceRaised = scheme?.surfaceContainerHigh ?: if (dark) Dark.surfaceRaised else Light.surfaceRaised
    val ink = scheme?.onSurface ?: if (dark) Dark.ink else Light.ink
    val inkMuted = scheme?.onSurfaceVariant ?: if (dark) Dark.inkMuted else Light.inkMuted
    val inkOnSubtle = scheme?.onSurfaceVariant ?: if (dark) Dark.inkOnSubtle else Light.inkOnSubtle
    val outline = scheme?.outlineVariant ?: if (dark) Dark.outline else Light.outline
    val outlineStrong = scheme?.outline ?: if (dark) Dark.outlineStrong else Light.outlineStrong
    val successInk = if (dark) Dark.successInk else Light.successInk
    val successSurface = if (dark) Dark.successSurface else Light.successSurface
    val warningInk = if (dark) Dark.warningInk else Light.warningInk
    val warningSurface = if (dark) Dark.warningSurface else Light.warningSurface
    val dangerInk = scheme?.error ?: if (dark) Dark.dangerInk else Light.dangerInk
    val dangerSurface = scheme?.errorContainer ?: if (dark) Dark.dangerSurface else Light.dangerSurface
    val onDanger = scheme?.onError ?: if (dark) Dark.onDanger else Light.onDanger
    val onAccentFill = scheme?.onPrimary ?: if (dark) Dark.onAccentFill else Light.onAccentFill
    val onMedia = if (dark) Dark.onMedia else Light.onMedia
    val accentFill = scheme?.primary ?: if (dark) accent.light else accent.base
    val accentInk = scheme?.primary ?: if (dark) accent.light else accent.inkLight
    val accentSoft = scheme?.let { it.primary.copy(alpha = Opacity.pressed).compositeOver(it.surface) }
        ?: if (dark) accent.softDark else accent.container
    /**
     * The faint tint of a row that waits for its reader, such as an unread notification; its text keeps its contrast.
     */
    val accentWash = accentInk.copy(alpha = Opacity.hover).compositeOver(surface)
    val overlay = Color.Black.copy(alpha = Opacity.overlay)
    val scrim = Color.Black.copy(alpha = Opacity.scrim)
}
