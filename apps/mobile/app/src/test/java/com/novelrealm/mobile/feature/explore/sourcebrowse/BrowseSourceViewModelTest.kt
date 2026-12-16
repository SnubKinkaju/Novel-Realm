package com.novelrealm.mobile.feature.explore.sourcebrowse

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.BrowseFavoriteRepository
import com.novelrealm.mobile.core.data.source.browse.BrowseRowsFixture
import com.novelrealm.mobile.core.data.source.browse.BrowsedSites
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.browse.SourceListing
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.settings.SourcePreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.store.plusAssign
import com.novelrealm.mobile.feature.explore.favorite.FavoriteQuestion
import com.novelrealm.mobile.feature.explore.novelgrid.BrowseLayout
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val preferences = SourcePreferences(InMemoryPreferenceStore(), deviceLanguage = "en")
    private lateinit var repository: SourceBrowseRepository
    private lateinit var favorites: BrowseFavoriteRepository
    private lateinit var rows: BrowseRowsFixture
    private lateinit var extensions: ExtensionsFixture

    private suspend fun TestScope.alphaId(): Long {
        extensions = ExtensionsFixture(SITES, folder.root, StandardTestDispatcher(testScheduler))

        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        rows = BrowseRowsFixture(DatabaseFixture.open(), folder.newFolder("covers"))
        repository = SourceBrowseRepository(BrowsedSites(registry, extensions.index, preferences), rows.browsed,
            StandardTestDispatcher(testScheduler))
        favorites = BrowseFavoriteRepository(rows.favorites, StandardTestDispatcher(testScheduler))
        extensions.index.load()
        preferences.addedExtensions += "alpha"
        runCurrent()

        return registry.sources.value.keys.single()
    }

    private fun viewModel(arguments: Map<String, Any>) = BrowseSourceViewModel(repository, favorites, preferences,
        LibraryPreferences(InMemoryPreferenceStore()), SavedStateHandle(arguments))

    @Test
    fun theLatestNovelsOpenAsAskedAndTheSourceBecomesTheLastUsed() = runTest {
        val id = alphaId()
        val model = viewModel(mapOf("sourceId" to id, "latest" to true))

        runCurrent()

        val state = model.uiState.value

        assertEquals(SourceListing.Latest, state.listing)
        assertEquals(BrowsedSource("Alpha", supportsLatest = true, homeUrl = "https://alpha.example.org"),
            state.source)
        assertEquals(id, preferences.lastUsedSource.get())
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

        assertEquals(MissingSource(null, "7"), model.uiState.value.missing)
    }

    @Test
    fun aSourceWhoseExtensionIsGoneIsTheStubOfItsStoredNameAndLanguage() = runTest {
        alphaId()

        val gone = SiteDefinition(schema = 1, revision = 1, minAppEngine = 1, key = "lumiere", name = "Lumière",
            language = "fr", baseUrl = "https://lumiere.example.org", kotlin = "Lumiere")

        rows.sources.storeCatalog(ExtensionCatalog.EMPTY.copy(revision = 1, sites = listOf(gone)))

        val model = viewModel(mapOf("sourceId" to HttpSource.generateId("lumiere")))

        advanceUntilIdle()

        assertEquals(MissingSource("Lumière", "Lumière (FR)"), model.uiState.value.missing)
    }

    @Test
    fun aLongPressAddsTheNovelAtOnceAndASecondTakesItOutWithAnUndo() = runTest {
        val model = viewModel(mapOf("sourceId" to alphaId()))
        val listed = rows.browsed.networkToLocalNovel(networkNovel())

        model.onAction(BrowseSourceAction.Hold(listed))
        advanceUntilIdle()

        val added = rows.novels.getNovelById(listed.id)

        model.onAction(BrowseSourceAction.Hold(added))
        advanceUntilIdle()

        val removed = model.uiState.value.favorite.removed

        assertTrue(added.favorite)
        assertFalse(rows.novels.getNovelById(listed.id).favorite)
        assertEquals(listed.id, removed?.id)

        model.onAction(BrowseSourceAction.UndoRemoval(checkNotNull(removed)))
        advanceUntilIdle()

        assertEquals(added.favoriteAt, rows.novels.getNovelById(listed.id).favoriteAt)
        assertNull(model.uiState.value.favorite.removed)
        assertEquals(emptyList<String>(), novelRequests())
    }

    @Test
    fun aNovelOfTheSameTitleInTheLibraryAsksBeforeTheNovelIsAdded() = runTest {
        val model = viewModel(mapOf("sourceId" to alphaId()))
        val kept = rows.browsed.networkToLocalNovel(networkNovel("A River", url = "/kept"))
        val listed = rows.browsed.networkToLocalNovel(networkNovel("A River", url = "/listed"))

        model.onAction(BrowseSourceAction.Hold(kept))
        advanceUntilIdle()
        model.onAction(BrowseSourceAction.Hold(listed))
        advanceUntilIdle()

        val question = model.uiState.value.favorite.question as FavoriteQuestion.Duplicates

        assertEquals(listOf(kept.id), question.duplicates.map { it.id })
        assertFalse(rows.novels.getNovelById(listed.id).favorite)

        model.onAction(BrowseSourceAction.AddDuplicate(question))
        advanceUntilIdle()

        assertNull(model.uiState.value.favorite.question)
        assertTrue(rows.novels.getNovelById(listed.id).favorite)
    }

    /** What the site was asked of a novel: a long press asks it nothing, the genres of its filters aside. */
    private fun novelRequests(): List<String> =
        extensions.site.requests.map { it.url.encodedPath }.filter { it.startsWith("/api/novels") }
}
