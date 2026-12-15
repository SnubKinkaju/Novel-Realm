package com.novelrealm.mobile.feature.explore.catalog

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.data.migration.FakeLibraryEditionApi
import com.novelrealm.mobile.core.data.migration.move.LibraryEditionRepository
import com.novelrealm.mobile.core.data.migration.settings.MigrationPreferencesStore
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.extensions.ExtensionListRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sources.SourceListRepository
import com.novelrealm.mobile.feature.explore.extensions.ExtensionsViewModel
import com.novelrealm.mobile.feature.explore.migratesources.MigrateSourcesViewModel
import com.novelrealm.mobile.feature.explore.sources.SourcesViewModel
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val SITES = listOf(
    TestSite("brumes", "Brumes et Lanternes", "fr"),
    TestSite("lumiere", "Lumière Nocturne", "fr", adult = true),
    TestSite("tidewater", "Tidewater Tales", logo = "tidewater"),
    TestSite("polyglot", "Polyglotte", "all"),
    TestSite("sakura", "Sakura Shosetsu", "ja"),
    TestSite("future", "Future Engine", "fr", minAppEngine = 2, logo = "future"),
    TestSite("aube", "Aube Fantastique", "fr"),
)

/**
 * Explorer as Mihon's Browse: the sources of the added extensions, then the extensions of the index, an added one with
 * Mihon's settings button, which opens its details, and another with its WebView and its install button.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ExploreScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val sites = UnconfinedTestDispatcher()

    private val details = mutableListOf<String>()

    private val navigation = ExploreNavigation({ _, _ -> }, {}, {}, { _, _ -> }, onExtensionDetails = { details += it })

    @Test
    fun theSourcesGroupThePinnedOnesAboveTheLanguagesAndTheExtensionsListTheIndex() {
        val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "fr")
        val extensions = ExtensionsFixture(SITES, folder.root, sites)
        val registry = extensions.registry(preferences.addedExtensions, CoroutineScope(sites))

        runBlocking { extensions.index.load() }
        listOf("brumes", "lumiere", "tidewater", "polyglot").forEach { preferences.setExtensionAdded(it, added = true) }
        preferences.setSourcePinned(registry.getCatalogueSources().first { it.name == "Tidewater Tales" }.id, true)

        screenshots.provide(SourcesViewModel::class.java, SourcesViewModel(SourceListRepository(registry, preferences)))
        screenshots.provide(ExtensionsViewModel::class.java,
            ExtensionsViewModel(ExtensionListRepository(extensions.index, preferences)))
        screenshots.provide(MigrateSourcesViewModel::class.java, MigrateSourcesViewModel(
            LibraryEditionRepository(FakeLibraryEditionApi(), LibraryMembership({ 1L })), extensions.index, preferences,
            MigrationPreferencesStore(InMemorySharedPreferences())))

        screenshots.capture("explore-sources", { screenshots.compose.onAllNodes(hasText("Tidewater Tales"))
            .fetchSemanticsNodes().isNotEmpty() }) { ExploreScreen(navigation) }

        screenshots.compose.onNodeWithText("Extensions").performClick()
        screenshots.compose.waitUntil { screenshots.compose.onAllNodes(hasText("Future Engine"))
            .fetchSemanticsNodes().isNotEmpty() }
        screenshots.record("explore-extensions")
        screenshots.compose.onAllNodesWithContentDescription("Paramètres")[0].performClick()

        assertEquals(listOf("brumes"), details)
    }
}
