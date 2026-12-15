package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.compose.ui.test.hasText
import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseFixture
import com.novelrealm.mobile.core.data.sheetreport.SheetFixtureContext
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.feature.explore.shelving.BrowseLibraryViewModel
import com.novelrealm.mobile.feature.explore.shelving.browseLibraryViewModel
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The browse of a source: its popular novels in the compact grid, under the listings and the filter. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class BrowseSourceScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val sites = UnconfinedTestDispatcher()

    @Test
    fun thePopularNovelsOfTheSourceFillTheGrid() {
        val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "fr")
        val extensions = ExtensionsFixture(listOf(TestSite("lumiere", "Lumière Nocturne", "fr")), folder.root,
            sites)
        val registry = extensions.registry(preferences.addedExtensions, CoroutineScope(sites))

        runBlocking { extensions.index.load() }
        preferences.setExtensionAdded("lumiere", added = true)

        val repository = SourceBrowseRepository(registry, extensions.index, preferences, sites)
        val route = SavedStateHandle(mapOf("sourceId" to registry.sources.value.keys.single()))

        val context = SheetFixtureContext(File(folder.root, "sheets"), CoroutineScope(sites), sites)
        val server = SheetFirstUseFixture(context) { registry.siteOf(it)?.key }

        screenshots.provide(BrowseSourceViewModel::class.java, BrowseSourceViewModel(repository,
            CatalogDisplayStore(InMemorySharedPreferences()), LibraryDisplayStore(InMemorySharedPreferences()), route))
        screenshots.provide(BrowseLibraryViewModel::class.java,
            browseLibraryViewModel(server, SourceNovelRepository(repository, registry, sites)))

        screenshots.capture("browse-source", { screenshots.compose.onAllNodes(hasText("A Quiet River"))
            .fetchSemanticsNodes().isNotEmpty() }) {
            BrowseSourceScreen(BrowseSourceNavigation({}, { _, _ -> }, { _, _ -> }))
        }
    }
}
