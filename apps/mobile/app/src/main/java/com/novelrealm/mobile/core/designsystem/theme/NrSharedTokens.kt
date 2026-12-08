package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The raw values of the kit: spacing, radii, sizes, type, motion, opacity and colours, which the Nr* tokens name. */
object NrSharedTokens {
    object Space {
        val none = 0.dp
        val hair = 2.dp
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp
        val section = 32.dp
        val hero = 48.dp
    }

    object Radius {
        val none = 0.dp
        val tiny = 4.dp
        val small = 8.dp
        val medium = 12.dp
        val large = 16.dp
        val hero = 24.dp
        val sheet = 28.dp
    }

    object Size {
        val touch = 48.dp
        val field = 56.dp
        val bar = 64.dp
        val expandedBar = 96.dp
        val row = 56.dp
        val twoLineRow = 72.dp
        val gridMin = 120.dp
        val iconMeta = 16.dp
        val iconCompact = 18.dp
        val iconInline = 20.dp
        val iconAction = 24.dp
        val iconState = 32.dp
    }

    object Type {
        val display = NrTypeMetrics(32, 40, 700, 0f)
        val headline = NrTypeMetrics(28, 36, 700, 0f)
        val title = NrTypeMetrics(22, 28, 600, 0f)
        val section = NrTypeMetrics(18, 24, 600, 0f)
        val item = NrTypeMetrics(16, 22, 600, 0.1f)
        val body = NrTypeMetrics(16, 24, 400, 0.5f)
        val secondary = NrTypeMetrics(14, 20, 400, 0.25f)
        val label = NrTypeMetrics(14, 20, 600, 0.1f)
        val meta = NrTypeMetrics(12, 16, 500, 0.2f)
    }

    object Duration {
        const val instant = 0
        const val fast = 100
        const val normal = 180
        const val enter = 240
        const val exit = 160
        const val fadeThrough = 200
        const val pulse = 900
    }

    object Curve {
        val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val decelerate = CubicBezierEasing(0f, 0f, 0.2f, 1f)
        val accelerate = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    }

    object Opacity {
        const val hover = 0.08f
        const val pressed = 0.12f
        const val disabledInk = 0.38f
        const val disabledFill = 0.12f
        const val overlay = 0.56f
        const val scrim = 0.45f
    }

    object Light {
        val canvas = Color(0xFFFAFAFA)
        val surface = Color(0xFFFFFFFF)
        val surfaceSubtle = Color(0xFFF4F4F5)
        val surfaceRaised = Color(0xFFFFFFFF)
        val ink = Color(0xFF0A0A0C)
        val inkMuted = Color(0xFF71717A)
        val inkOnSubtle = Color(0xFF63636D)
        val outline = Color(0xFFE4E4E7)
        val outlineStrong = Color(0xFF63636D)
        val successInk = Color(0xFF166534)
        val successSurface = Color(0xFFDCFCE7)
        val warningInk = Color(0xFF854D0E)
        val warningSurface = Color(0xFFFEF3C7)
        val dangerInk = Color(0xFFB91C1C)
        val dangerSurface = Color(0xFFFEE2E2)
        val onDanger = Color(0xFFFFFFFF)
        val onAccentFill = Color(0xFF0A0A0C)
        val onMedia = Color(0xFFFFFFFF)
    }

    object Dark {
        val canvas = Color(0xFF0A0A0C)
        val surface = Color(0xFF17171B)
        val surfaceSubtle = Color(0xFF232329)
        val surfaceRaised = Color(0xFF232329)
        val ink = Color(0xFFF4F4F5)
        val inkMuted = Color(0xFFA1A1AA)
        val inkOnSubtle = Color(0xFFA1A1AA)
        val outline = Color(0xFF3F3F46)
        val outlineStrong = Color(0xFF85858F)
        val successInk = Color(0xFF86EFAC)
        val successSurface = Color(0xFF143223)
        val warningInk = Color(0xFFFCD34D)
        val warningSurface = Color(0xFF332913)
        val dangerInk = Color(0xFFFCA5A5)
        val dangerSurface = Color(0xFF3B1C22)
        val onDanger = Color(0xFF0A0A0C)
        val onAccentFill = Color(0xFF0A0A0C)
        val onMedia = Color(0xFFFFFFFF)
    }

    object Accents {
        val crimson = AccentPalette(
            Color(0xFFF43F5E), Color(0xFFE11D48), Color(0xFFFB7185),
            Color(0xFFBE123C), Color(0xFFFFD9DE), Color(0xFF3B252C),
        )

        val ember = AccentPalette(
            Color(0xFFF97316), Color(0xFFEA580C), Color(0xFFFB923C),
            Color(0xFF9A3412), Color(0xFFFFE0C7), Color(0xFF3B2B20),
        )

        val amber = AccentPalette(
            Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFFFBBF24),
            Color(0xFF92400E), Color(0xFFFCEBC4), Color(0xFF3B321C),
        )

        val emerald = AccentPalette(
            Color(0xFF10B981), Color(0xFF059669), Color(0xFF34D399),
            Color(0xFF065F46), Color(0xFFC9F2E2), Color(0xFF1C352F),
        )

        val azure = AccentPalette(
            Color(0xFF3B82F6), Color(0xFF2563EB), Color(0xFF60A5FA),
            Color(0xFF1D4ED8), Color(0xFFD4E3FF), Color(0xFF232E3F),
        )

        val violet = AccentPalette(
            Color(0xFF8B5CF6), Color(0xFF7C3AED), Color(0xFFA78BFA),
            Color(0xFF6D28D9), Color(0xFFE6DCFD), Color(0xFF2E2A3F),
        )
    }
}

data class NrTypeMetrics(val size: Int, val line: Int, val weight: Int, val tracking: Float)
