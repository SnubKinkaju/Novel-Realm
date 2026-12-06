package com.novelrealm.mobile.feature.explore.catalog

import com.novelrealm.mobile.core.data.catalog.novelResponse
import com.novelrealm.mobile.core.network.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExploreUiStateTest {
    @Test
    fun recentSuggestionsOnlyAppearInAnOpenBlankSearch() {
        val browse = ExploreUiState(recentQueries = listOf("Marees"))
        val search = browse.copy(searching = true)
        assertFalse(browse.showsSuggestions)
        assertEquals(true, search.showsSuggestions)
        assertFalse(search.copy(filter = search.filter.copy(query = "ab")).showsSuggestions)
    }

    @Test
    fun historyAndReaderResultsDoNotRequestCataloguePages() {
        assertFalse(ExploreUiState().canLoadNextPage)
        assertFalse(ExploreUiState(tab = SearchTab.Readers).canLoadNextPage)
        assertFalse(ExploreUiState(isLoading = true).canLoadNextPage)
    }

    @Test
    fun failedRefreshKeepsTheVisibleNovelsAndSuspendsPagination() {
        val books = listOf(novelResponse(1))
        val previous = ExploreUiState(novels = books, isLoading = true)
        val offline = ApiResult.Error(null, "offline")

        val refreshed = previous.withFailure(offline, first = true)

        assertEquals(books, refreshed.novels)
        assertEquals(offline, refreshed.error)
        assertFalse(refreshed.isLoading)
        assertFalse(refreshed.canLoadNextPage)
    }
}
