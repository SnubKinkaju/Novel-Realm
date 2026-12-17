package com.novelrealm.mobile.core.data.source.index

import com.novelrealm.mobile.core.data.source.filter.ThemeFilterOptions
import com.novelrealm.mobile.core.data.source.lightnovelwp.LightNovelWpSettings
import com.novelrealm.mobile.core.data.source.madara.MadaraSettings
import com.novelrealm.mobile.core.data.source.registry.SourceFactory
import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The submodule `extensions/`, the pinned copy of novel-realm/extensions, from `apps/mobile/app`. */
private val EXTENSIONS = File("../../../extensions")

private const val REBUILD = "Run `node build-index.mjs` in novel-realm/extensions, then move the submodule to it"

/** The settings class of each engine, by the kind a theme file gives. */
private val SETTINGS_OF_ENGINES: Map<String, KSerializer<*>> = mapOf(
    "madara" to MadaraSettings.serializer(),
    "lightnovelwp" to LightNovelWpSettings.serializer(),
)

private val strict = Json { ignoreUnknownKeys = false }

/** The folder of the extensions as the app reads it: an index that matches its files, files that decode. */
class ExtensionsFolderGateTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val index = ExtensionDecoder.index(File(EXTENSIONS, "index.json").readBytes())

    private fun bytesOf(entry: ExtensionEntry): ByteArray? =
        File(EXTENSIONS, entry.path).takeIf { it.isFile }?.readBytes()

    private fun revisionOf(entry: ExtensionEntry, bytes: ByteArray): Int =
        if (entry in index.themes) ExtensionDecoder.theme(bytes).revision else ExtensionDecoder.site(bytes).revision

    @Test
    fun theIndexGivesTheSha256AndTheRevisionOfEachFile() {
        val stale = (index.themes + index.sites).mapNotNull { entry ->
            val bytes = bytesOf(entry)
            val sha256 = bytes?.let(::sha256Hex)
            val revision = bytes?.let { revisionOf(entry, it) }
            val listed = "the index has ${entry.sha256} and ${entry.revision}"

            "${entry.path}: expected sha256 $sha256 and revision $revision, $listed"
                .takeIf { sha256 != entry.sha256 || revision != entry.revision }
        }

        assertEquals(REBUILD, emptyList<String>(), stale)
    }

    @Test
    fun theIndexListsEveryFileOfTheFolder() {
        val listed = (index.themes + index.sites).map { it.path }.toSet()
        val files = listOf("themes", "sites").flatMap { kind ->
            File(EXTENSIONS, kind).walk().filter { it.isFile && it.extension == "json" }
                .map { it.relativeTo(EXTENSIONS).invariantSeparatorsPath }.toList()
        }

        assertTrue(files.isNotEmpty())
        assertEquals(REBUILD, emptyList<String>(), files.filterNot { it in listed }.sorted())
    }

    @Test
    fun theIndexGivesTheSha256OfTheLogoEachSiteNames() {
        val stale = index.sites.mapNotNull { entry ->
            val named = ExtensionDecoder.site(read(entry)).icon
            val bytes = named?.let { File(EXTENSIONS, it) }?.takeIf { it.isFile }?.readBytes()
            val expected = named?.let { ExtensionIcon(it, bytes?.let(::sha256Hex).orEmpty()) }

            "${entry.path}: the site names $expected, the index lists ${entry.icon}".takeIf { expected != entry.icon }
        }

        assertEquals(REBUILD, emptyList<String>(), stale)
    }

    @Test
    fun everyLogoOfTheFolderIsOneASiteNames() {
        val named = index.sites.mapNotNull { it.icon }
        val files = File(EXTENSIONS, "icons").walk().filter { it.isFile }
            .map { it.relativeTo(EXTENSIONS).invariantSeparatorsPath }.toList()

        assertTrue(files.isNotEmpty())
        assertEquals(emptyList<ExtensionIcon>(), named.filterNot { it.hasSafePath })
        assertEquals(REBUILD, emptyList<String>(), files.filterNot { file -> named.any { it.path == file } }.sorted())
    }

    @Test
    fun eachFileSitsAtThePathOfItsKey() {
        val themes = index.themes.map { it.path to "themes/${ExtensionDecoder.theme(read(it)).key}.json" }
        val sites = index.sites.map { entry ->
            ExtensionDecoder.site(read(entry)).let { entry.path to "sites/${it.language}/${it.key}.json" }
        }

        val misplaced = (themes + sites).filter { (path, expected) -> path != expected }

        assertEquals(emptyList<Pair<String, String>>(), misplaced)
    }

    @Test
    fun theFolderAsksNothingOfANewerApp() {
        val newer = (index.themes + index.sites).filter { it.minAppEngine > AppEngine.VERSION }.map { it.path }

        assertTrue(index.schema <= AppEngine.FILE_SCHEMA && index.minAppEngine <= AppEngine.VERSION)
        assertEquals(emptyList<String>(), newer)
    }

    @Test
    fun eachSiteHasASource() {
        val factory = SourceFactory(OkHttpClient(), folder.root, CoroutineScope(Job()))
        val themes = index.themes.map { ExtensionDecoder.theme(read(it)) }
        val orphans = index.sites.map { ExtensionDecoder.site(read(it)) }.filter { factory.create(it, themes) == null }

        assertEquals(emptyList<String>(), orphans.map { it.key })
    }

    // The engines read their settings leniently, so that an older app reads a newer file: here every key must be one
    // the engine reads, which catches a key misspelt in a theme file.
    @Test
    fun eachThemeHoldsOnlyWhatItsEngineReads() {
        val unread = index.themes.map { ExtensionDecoder.theme(read(it)) }.mapNotNull { theme ->
            val settings = SETTINGS_OF_ENGINES[theme.engine.kind] ?: return@mapNotNull "${theme.key}: no engine"

            runCatching {
                strict.decodeFromJsonElement(settings, theme.defaults)
                strict.decodeFromJsonElement(ThemeVocabulary.serializer(), theme.vocabulary)
                strict.decodeFromJsonElement(ThemeFilterOptions.serializer(), theme.filters)
            }.exceptionOrNull()?.let { "${theme.key}: ${it.message}" }
        }

        assertEquals(emptyList<String>(), unread)
    }

    private fun read(entry: ExtensionEntry): ByteArray = checkNotNull(bytesOf(entry)) { "${entry.path} is missing" }
}
