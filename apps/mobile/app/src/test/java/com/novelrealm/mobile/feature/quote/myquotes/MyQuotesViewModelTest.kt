package com.novelrealm.mobile.feature.quote.myquotes

import app.cash.turbine.test
import com.novelrealm.client.model.NovelQuoteCountResponse
import com.novelrealm.client.model.PageResponseQuoteResponse
import com.novelrealm.client.model.QuoteAnchorResponse
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.passage.quote
import com.novelrealm.mobile.core.data.passage.quotePage
import com.novelrealm.mobile.feature.quote.filter.QuoteFilters
import com.novelrealm.mobile.feature.quote.filter.QuotePeriod
import com.novelrealm.mobile.feature.quote.filter.QuoteSort
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 4L
private const val CHAPTER_ID = 9L
private const val BLOCK_INDEX = 12
private const val LOST_BLOCK_INDEX = -1
private const val TOTAL = 5L

private val FIRST = quote(id = 1, novelId = NOVEL_ID, chapterId = CHAPTER_ID, quotedText = "La pluie tombait.")
private val SECOND = quote(id = 2, novelId = NOVEL_ID, chapterId = CHAPTER_ID, quotedText = "Puis le silence.")
private val THIRD = quote(id = 3, novelId = NOVEL_ID, chapterId = CHAPTER_ID, quotedText = "Et la lune.")
private val DUNE = NovelQuoteCountResponse(count = TOTAL, novelId = NOVEL_ID, novelTitle = "Dune")
private val DEFAULT_QUERY = QuoteFilter()

@OptIn(ExperimentalCoroutinesApi::class)
class MyQuotesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mapOf(
        0 to quotePage(content = listOf(FIRST, SECOND), page = 0, totalElements = TOTAL, totalPages = 2),
        1 to quotePage(content = listOf(SECOND, THIRD), page = 1, totalElements = TOTAL, totalPages = 2),
    )

    private var anchors: Map<Long, QuoteAnchorResponse> = emptyMap()
    private val listings = mutableListOf<Pair<QuoteFilter, Int>>()
    private val deletedIds = mutableListOf<Long>()
    private var countRequests = 0

    private val quoteApi = FakeQuoteApi().apply {
        onList = { filters, page ->
            listings += filters to page
            pages[page] ?: quotePage()
        }

        onCounts = {
            countRequests += 1
            listOf(DUNE)
        }

        onAnchor = { quoteId -> anchors.getValue(quoteId) }
        onDelete = { quoteId -> deletedIds += quoteId }
    }

    private fun createViewModel() = MyQuotesViewModel(QuoteRepository(quoteApi))

    @Test
    fun openingLoadsTheFirstPageAndTheCountsPerNovel() = runTest {
        val state = createViewModel().uiState.value

        assertEquals(listOf(FIRST, SECOND), state.quotes)
        assertEquals(TOTAL, state.total)
        assertEquals(listOf(DUNE), state.counts)
        assertFalse(state.isLoading)
        assertFalse(state.endReached)
        assertEquals(listOf(DEFAULT_QUERY to 0), listings)
    }

    @Test
    fun loadMoreAppendsTheNextPageWithoutDuplicatesThenStopsAtTheLast() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(MyQuotesAction.LoadMore)
        viewModel.onAction(MyQuotesAction.LoadMore)

        assertEquals(listOf(FIRST, SECOND, THIRD), viewModel.uiState.value.quotes)
        assertTrue(viewModel.uiState.value.endReached)
        assertEquals(listOf(0, 1), listings.map { it.second })
    }

    @Test
    fun typingSearchesOnlyTheQueryTheReaderStopsOn() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(MyQuotesAction.Search("l"))
        viewModel.onAction(MyQuotesAction.Search("lu"))
        viewModel.onAction(MyQuotesAction.Search("lune"))
        advanceTimeBy(SEARCH_DEBOUNCE_MILLISECONDS - 1)
        runCurrent()
        assertEquals(1, listings.size)

        advanceUntilIdle()
        assertEquals(listOf(DEFAULT_QUERY, QuoteFilter(query = "lune")), listings.map { it.first })
    }

    @Test
    fun aNewCriterionReloadsFromTheFirstPageAndAnUnchangedOneDoesNot() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(MyQuotesAction.LoadMore)

        viewModel.onAction(MyQuotesAction.ChangeFilters(QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest)))
        viewModel.onAction(MyQuotesAction.ChangeFilters(QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest)))

        val expected = QuoteFilter(novelId = NOVEL_ID, sort = QuoteFilter.SORT_OLDEST) to 0
        assertEquals(expected, listings.last())
        assertEquals(3, listings.size)
    }

    @Test
    fun aSlowAnswerToEarlierCriteriaNeverReplacesTheCurrentList() = runTest {
        val oldestAnswer = CompletableDeferred<PageResponseQuoteResponse>()
        quoteApi.onList = { filters, _ ->
            if (filters.sort == QuoteFilter.SORT_OLDEST) {
                oldestAnswer.await()
            } else {
                quotePage(listOf(FIRST), totalPages = 1)
            }
        }

        val viewModel = createViewModel()

        viewModel.onAction(MyQuotesAction.ChangeFilters(QuoteFilters(sort = QuoteSort.Oldest)))
        viewModel.onAction(MyQuotesAction.ChangeFilters(QuoteFilters()))
        oldestAnswer.complete(quotePage(listOf(THIRD), totalPages = 1))

        assertEquals(QuoteFilters(), viewModel.uiState.value.filters)
        assertEquals(listOf(FIRST), viewModel.uiState.value.quotes)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun clearingEverythingDropsTheSearchAlongWithTheCriteria() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(MyQuotesAction.ChangeFilters(QuoteFilters(period = QuotePeriod.Week)))
        viewModel.onAction(MyQuotesAction.Search("pluie"))

        viewModel.onAction(MyQuotesAction.ClearAll)
        advanceUntilIdle()

        assertEquals(QuoteFilters(), viewModel.uiState.value.filters)
        assertEquals("", viewModel.uiState.value.search)
        assertEquals(DEFAULT_QUERY to 0, listings.last())
    }

    @Test
    fun deletingAQuoteRemovesItAndRefreshesTheCounts() = runTest {
        val viewModel = createViewModel()

        viewModel.onAction(MyQuotesAction.Delete(FIRST))

        assertEquals(listOf(SECOND), viewModel.uiState.value.quotes)
        assertEquals(TOTAL - 1, viewModel.uiState.value.total)
        assertEquals(listOf(FIRST.id), deletedIds)
        assertEquals(2, countRequests)
    }

    @Test
    fun aLivePassageOpensOnceAndADeadOneIsReported() = runTest {
        val liveAnchor = QuoteAnchorResponse(alive = true, BLOCK_INDEX, CHAPTER_ID, NOVEL_ID)
        val deadAnchor = QuoteAnchorResponse(alive = false, LOST_BLOCK_INDEX, CHAPTER_ID, NOVEL_ID)
        anchors = mapOf(FIRST.id to liveAnchor, SECOND.id to deadAnchor)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            skipItems(1)

            viewModel.onAction(MyQuotesAction.OpenPassage(FIRST))
            assertEquals(PassageTarget(NOVEL_ID, CHAPTER_ID, BLOCK_INDEX), awaitItem().navigateTo)

            viewModel.onAction(MyQuotesAction.NavigationHandled)
            assertNull(awaitItem().navigateTo)

            viewModel.onAction(MyQuotesAction.OpenPassage(SECOND))

            val reported = awaitItem()
            assertEquals(DEAD_PASSAGE_MESSAGE, reported.actionError)
            assertNull(reported.navigateTo)
        }
    }

    @Test
    fun aFailedLoadShowsWhyInsteadOfTheList() = runTest {
        quoteApi.onList = { _, _ -> throw IOException("timeout") }

        val state = createViewModel().uiState.value

        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", state.error)
        assertFalse(state.isLoading)
        assertTrue(state.quotes.isEmpty())
    }
}
