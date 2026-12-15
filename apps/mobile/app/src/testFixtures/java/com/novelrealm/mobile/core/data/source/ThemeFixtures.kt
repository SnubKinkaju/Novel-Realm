package com.novelrealm.mobile.core.data.source

import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeDefinition
import com.novelrealm.mobile.core.data.source.index.ExtensionDecoder
import com.novelrealm.mobile.core.data.source.theme.FilterDataCache
import com.novelrealm.mobile.core.data.source.theme.ThemeSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** The folder `extensions/` of the repository, from `apps/mobile/app`, where Gradle runs the unit tests. */
val EXTENSIONS_FOLDER = File("../../../extensions")

private val overridesJson = Json { ignoreUnknownKeys = true }

/** The theme file [key] of the repository, as the app decodes it. */
fun themeFile(key: String): ThemeDefinition =
    ExtensionDecoder.theme(File(EXTENSIONS_FOLDER, "themes/$key.json").readBytes())

/** A site of the theme [theme] at [baseUrl], its [overrides] written as the JSON of a site file. */
fun themedSite(theme: String, baseUrl: String, overrides: String = "{}"): SiteDefinition = SiteDefinition(
    schema = 1,
    revision = 1,
    minAppEngine = 1,
    key = "$theme-test",
    name = "${theme.replaceFirstChar(Char::uppercase)} Test",
    language = "en",
    baseUrl = baseUrl,
    theme = theme,
    overrides = overridesJson.decodeFromString(JsonObject.serializer(), overrides),
)

/** The settings of [site] with the theme file of the repository it names. */
fun themeSettingsOf(site: SiteDefinition): ThemeSettings = ThemeSettings(themeFile(checkNotNull(site.theme)), site)

/** The file a source of [folder] keeps its filter data in, with [filterCacheIn]. */
fun filterFileIn(folder: File): File = File(folder, "filters.json")

/**
 * A cache of filter data kept in [folder], whose reads and fetches run in [fetches]: unless given, a scope of their own
 * that runs them at once, so that the file is read when the cache is built.
 */
fun filterCacheIn(
    folder: File,
    fetches: CoroutineScope = CoroutineScope(Job() + Dispatchers.Unconfined),
): FilterDataCache = FilterDataCache(filterFileIn(folder), fetches)
