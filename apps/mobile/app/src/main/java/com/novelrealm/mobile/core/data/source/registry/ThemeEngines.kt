package com.novelrealm.mobile.core.data.source.registry

import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.lightnovelwp.LightNovelWp
import com.novelrealm.mobile.core.data.source.madara.CatalogueMode
import com.novelrealm.mobile.core.data.source.madara.Madara
import com.novelrealm.mobile.core.data.source.madara.MadaraCatalogue
import com.novelrealm.mobile.core.data.source.madara.MadaraNoAjax
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.data.source.theme.ThemeSettings
import okhttp3.OkHttpClient

/** What builds the source of a site of a theme: from its settings, the client of the sites and its filter cache. */
typealias ThemeEngine = (ThemeSettings, OkHttpClient, FilterDataCache) -> CatalogueSource

/**
 * A source class of the app that extends the engine of the theme [engine], as a keiyoushi site of a multisrc theme
 * extends it: it overrides the hooks its site needs, and reads the rest from the theme file and its site file. [build]
 * is its constructor.
 */
class ThemedSource(val engine: String, val build: ThemeEngine)

/**
 * The engines of the themes of this build, by the kind a theme file gives in `engine.kind`: the closed list a theme
 * file chooses from. A new engine ships with an app update, and the theme files it reads raise their `minAppEngine`.
 */
internal val THEME_ENGINES: Map<String, ThemeEngine> = mapOf(
    "madara" to ::madaraSource,
    "lightnovelwp" to ::LightNovelWp,
)

/**
 * The source classes of the app that extend the engine of a theme, by the name a site file gives in `kotlin` beside
 * its `theme`; a site class of a theme is added here as `"Name" to ThemedSource("madara", ::Name)`.
 */
internal val THEMED_SOURCES: Map<String, ThemedSource> = emptyMap()

// A site of Madara reads its catalogue from admin-ajax.php, or from the archive pages where it is closed.
private fun madaraSource(settings: ThemeSettings, network: OkHttpClient, cache: FilterDataCache): CatalogueSource =
    when (settings.decodeSection("catalogue", MadaraCatalogue.serializer()).mode) {
        CatalogueMode.AJAX -> Madara(settings, network, cache)
        CatalogueMode.HTML -> MadaraNoAjax(settings, network, cache)
    }
