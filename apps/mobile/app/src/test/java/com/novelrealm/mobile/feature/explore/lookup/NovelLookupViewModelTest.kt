package com.novelrealm.mobile.feature.explore.lookup

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.catalog.CatalogSearchFixture
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.data.catalog.novelPage
import com.novelrealm.mobile.core.data.catalog.novelResponse
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val FANTASY_ID = 3L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class NovelLookupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val search = CatalogSearchFixture()

    private fun viewModel(arguments: Map<String, Any>) =
        NovelLookupViewModel(search.repository(), SavedStateHandle(arguments))

    @Test
    fun aGenreListsItsNovelsByPopularityFromTheServer() = runTest {
        search.catalogue = { _, _ -> novelPage(novelResponse(1), novelResponse(2)) }

        val state = viewModel(mapOf("term" to "Fantasy", "genreId" to FANTASY_ID)).uiState.value

        val byPopularity = NovelFilter(query = null, genres = setOf(FANTASY_ID), sort = "popularity", ascending = false)

        assertEquals(listOf(byPopularity), search.novelRequests)
        assertEquals(listOf(1L, 2L), state.novels.map { it.id })
        assertTrue(state.endReached)
    }

    @Test
    fun aTermSearchesTheServerAndTheNextPageAddsToTheList() = runTest {
        search.catalogue = { _, page -> novelPage(novelResponse(page + 1L), number = page, pages = 2) }

        val model = viewModel(mapOf("term" to " mer "))

        model.onAction(NovelLookupAction.LoadMore)

        assertEquals(listOf(NovelFilter(query = "mer", sort = "popularity")), search.novelRequests.distinct())
        assertEquals(listOf(1L, 2L), model.uiState.value.novels.map { it.id })
        assertFalse(model.uiState.value.canLoadNextPage)
    }

    @Test
    fun aFailedFirstPageIsRetried() = runTest {
        var fail = true

        search.catalogue = { _, _ -> if (fail) throw IOException("offline") else novelPage(novelResponse(1)) }

        val model = viewModel(mapOf("term" to "mer"))
        val failed = model.uiState.value.error

        fail = false
        model.onAction(NovelLookupAction.Retry)

        assertTrue(failed != null)
        assertNull(model.uiState.value.error)
        assertEquals(listOf(1L), model.uiState.value.novels.map { it.id })
    }
}
