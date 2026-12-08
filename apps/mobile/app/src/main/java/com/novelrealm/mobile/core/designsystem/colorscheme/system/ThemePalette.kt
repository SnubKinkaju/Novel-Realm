// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.colorscheme.system

enum class ThemePalette(val id: String, val label: String) {
    DEFAULT("novel-realm", "Novel Realm"),
    MONET("monet", "Dynamique"),
    BANNER("banner", "À partir de la bannière"),
    CATPPUCCIN("catppuccin", "Catppuccin"),
    GREEN_APPLE("green-apple", "Pomme verte"),
    LAVENDER("lavender", "Lavande"),
    MIDNIGHT_DUSK("midnight-dusk", "Crépuscule de minuit"),
    NORD("nord", "Nord"),
    STRAWBERRY_DAIQUIRI("strawberry-daiquiri", "Daiquiri aux fraises"),
    TAKO("tako", "Tako"),
    TEALTURQUOISE("teal-turquoise", "Bleu canard et turquoise"),
    TIDAL_WAVE("tidal-wave", "Raz-de-marée"),
    YINYANG("yin-yang", "Yin & Yang"),
    YOTSUBA("yotsuba", "Yotsuba"),
    TOKYONIGHT("tokyo-night", "Tokyo Night"),
    MONOCHROME("monochrome", "Monochrome");

    companion object {
        fun named(id: String?): ThemePalette? = entries.firstOrNull { it.id == id }

        /** Mihon's list: no Monet before Android 12, and no [BANNER] without a banner colourful enough to draw from. */
        fun available(dynamic: Boolean, banner: Boolean = true) =
            entries.filter { (it != MONET || dynamic) && (it != BANNER || banner) }
    }
}

/** [seed] is the colour of the signed-in member's banner, which [ThemePalette.BANNER] draws the app from. */
data class PaletteOptions(val theme: ThemePalette = ThemePalette.DEFAULT, val pureBlack: Boolean = false,
    val seed: Int? = null) {
    companion object {
        fun fromId(id: String?, pureBlack: Boolean) = PaletteOptions(ThemePalette.named(id) ?: ThemePalette.DEFAULT,
            pureBlack)
    }
}
