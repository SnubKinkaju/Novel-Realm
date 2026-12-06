// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.preferences

enum class AppTheme(val id: String, val label: String) {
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
        fun named(id: String?): AppTheme? = entries.firstOrNull { it.id == id }

        fun available(dynamic: Boolean) = entries.filter { it != MONET || dynamic }
    }
}

data class AppThemeChoice(val theme: AppTheme = AppTheme.DEFAULT, val pureBlack: Boolean = false)
