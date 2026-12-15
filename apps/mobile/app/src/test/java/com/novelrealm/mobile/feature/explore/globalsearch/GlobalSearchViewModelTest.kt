package com.novelrealm.mobile.feature.explore.globalsearch

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

private val SITES = listOf(TestSite("alpha", "Alpha"), TestSite("zeta", "Zeta"))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class GlobalSearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")
    private lateinit var extensions: ExtensionsFixture
    private lateinit var repository: GlobalSearchRepository

    private suspend fun TestScope.viewModel(query: String): GlobalSearchViewModel {
        extensions = ExtensionsFixture(SITES, folder.root, StandardTestDispatcher(testScheduler))

        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)

        repository = GlobalSearchRepository(registry, preferences, StandardTestDispatcher(testScheduler))

        extensions.index.load()
        SITES.forEach { preferences.setExtensionAdded(it.key, added = true) }
        runCurrent()
        preferences.setSourcePinned(registry.getCatalogueSources().first { it.name == "Zeta" }.id, pinned = true)

        return GlobalSearchViewModel(repository, SavedStateHandle(mapOf("query" to query)))
    }

    private fun GlobalSearchViewModel.results() = uiState.value.items.map { search ->
        val result = search.result as SearchItemResult.Success

        search.source.name to result.novels.size
    }

    private fun searches() = extensions.site.requests.count { it.url.encodedPath == "/api/series" }

    @Test
    fun theQueryOfTheRouteSearchesThePinnedSources() = runTest {
        val model = viewModel("heavens")

        model.answered()

        assertEquals(listOf("Zeta" to 2), model.results())
        assertEquals(1 to 1, model.uiState.value.progress to model.uiState.value.total)
    }

    @Test
    fun aFirstSearchShowsThePinnedSourcesWithOrWithoutResultsAsMihon() = runTest {
        val model = viewModel("heavens")

        runCurrent()

        assertTrue(model.uiState.value.pinnedOnly)
        assertFalse(model.uiState.value.onlyShowHasResults)
    }

    @Test
    fun widerSourcesForTheSameQueryAskOnlyTheSourcesNotAskedYet() = runTest {
        val model = viewModel("heavens")

        model.answered()
        model.onAction(GlobalSearchAction.SetPinnedOnly(false))
        model.answered()

        assertEquals(listOf("Zeta" to 2, "Alpha" to 2), model.results())
        assertEquals(2, searches())
    }

    @Test
    fun aNewQueryAsksEverySourceAgainAndTheSameOneAsksNothing() = runTest {
        val model = viewModel("heavens")

        model.answered()
        model.onAction(GlobalSearchAction.Search)

        val unchanged = searches()

        model.onAction(GlobalSearchAction.ChangeQuery("river"))
        model.onAction(GlobalSearchAction.Search)
        model.answered()

        val last = extensions.site.requests.last { it.url.encodedPath == "/api/series" }

        assertEquals(1, unchanged)
        assertEquals(2, searches())
        assertEquals("river", last.url.queryParameter("q"))
    }

    @Test
    fun anEmptyQueryWaitsForTheMember() = runTest {
        val model = viewModel("")

        runCurrent()

        assertEquals(emptyList<SourceSearch>(), model.uiState.value.items)
        assertEquals(0, searches())
    }

    @Test
    fun aQueryTypedButNotSearchedYetSaysNothingOfTheSources() = runTest {
        val model = viewModel("")

        model.onAction(GlobalSearchAction.ChangeQuery("h"))
        runCurrent()

        assertFalse(model.uiState.value.noSources)
        assertNull(model.uiState.value.searchedQuery)
    }

    @Test
    fun theFilterOfTheSourcesWithResultsIsKeptForTheNextSearch() = runTest {
        val model = viewModel("heavens")

        runCurrent()
        model.onAction(GlobalSearchAction.ToggleHasResults)
        runCurrent()

        val next = GlobalSearchViewModel(repository, SavedStateHandle(mapOf("query" to "river")))

        runCurrent()

        assertTrue(model.uiState.value.onlyShowHasResults)
        assertTrue(next.uiState.value.onlyShowHasResults)
        assertTrue(preferences.hasResultsOnly.value)
    }
}

/** The state once every source answered, on the threads of OkHttp. */
private suspend fun GlobalSearchViewModel.answered() = uiState.first { it.total > 0 && it.progress == it.total }
