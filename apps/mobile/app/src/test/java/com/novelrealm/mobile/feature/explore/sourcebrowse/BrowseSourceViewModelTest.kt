package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.catalog.CatalogDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.browse.SourceListing
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.feature.explore.novelgrid.BrowseLayout
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val SITES = listOf(TestSite("alpha", "Alpha"))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class BrowseSourceViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")
    private val display = InMemorySharedPreferences()
    private lateinit var repository: SourceBrowseRepository

    private suspend fun TestScope.alphaId(): Long {
        val extensions = ExtensionsFixture(SITES, folder.root, StandardTestDispatcher(testScheduler))
        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        repository =
            SourceBrowseRepository(registry, extensions.index, preferences, StandardTestDispatcher(testScheduler))
        extensions.index.load()
        preferences.setExtensionAdded("alpha", added = true)
        runCurrent()

        return registry.sources.value.keys.single()
    }

    private fun viewModel(arguments: Map<String, Any>) = BrowseSourceViewModel(repository, CatalogDisplayStore(display),
        LibraryDisplayStore(InMemorySharedPreferences()), SavedStateHandle(arguments))

    @Test
    fun theLatestNovelsOpenAsAskedAndTheSourceBecomesTheLastUsed() = runTest {
        val id = alphaId()
        val model = viewModel(mapOf("sourceId" to id, "latest" to true))

        runCurrent()

        val state = model.uiState.value

        assertEquals(SourceListing.Latest, state.listing)
        assertEquals(BrowsedSource("Alpha", supportsLatest = true, homeUrl = "https://alpha.example.org",
            coverHeaders = mapOf("Referer" to "https://alpha.example.org/")), state.source)
        assertEquals(id, preferences.lastUsedSource.value)
    }

    @Test
    fun aSearchFromTheRouteKeepsItsQueryAndClosingItReturnsToThePopularNovels() = runTest {
        val model = viewModel(mapOf("sourceId" to alphaId(), "query" to "heavens"))

        runCurrent()

        val searched = model.uiState.value

        model.onAction(BrowseSourceAction.ChangeQuery(null))

        assertEquals("heavens", (searched.listing as SourceListing.Search).query)
        assertEquals("heavens", searched.toolbarQuery)
        assertEquals(SourceListing.Popular, model.uiState.value.listing)
        assertNull(model.uiState.value.toolbarQuery)
    }

    @Test
    fun aGenreNoFilterOffersIsSearchedAsText() = runTest {
        val model = viewModel(mapOf("sourceId" to alphaId(), "query" to "Fantasy", "genre" to true))

        runCurrent()

        assertEquals("Fantasy", (model.uiState.value.listing as SourceListing.Search).query)
    }

    @Test
    fun applyingTheFiltersKeepsTheQueryAndTheLayoutIsKeptForTheNextBrowse() = runTest {
        val id = alphaId()
        val model = viewModel(mapOf("sourceId" to id))

        runCurrent()
        model.onAction(BrowseSourceAction.Search("river"))
        model.onAction(BrowseSourceAction.ApplyFilters)
        model.onAction(BrowseSourceAction.SetLayout(BrowseLayout.List))
        runCurrent()

        assertEquals("river", (model.uiState.value.listing as SourceListing.Search).query)
        assertEquals(BrowseLayout.List, viewModel(mapOf("sourceId" to id)).uiState.value.layout)
    }

    @Test
    fun aSourceNoLongerAddedIsMissing() = runTest {
        alphaId()

        val model = viewModel(mapOf("sourceId" to 7L))

        advanceUntilIdle()

        assertTrue(model.uiState.value.missing)
    }
}
