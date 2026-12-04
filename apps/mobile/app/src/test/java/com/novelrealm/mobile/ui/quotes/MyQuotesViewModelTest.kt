package com.novelrealm.mobile.ui.quotes

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.passage.FakeQuoteApi
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.NovelQuoteCountDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteAnchorDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import com.novelrealm.mobile.data.repository.passage.QuoteRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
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

private const val NOVEL_ID = 4L
private const val CHAPTER_ID = 9L
private const val BLOCK_INDEX = 12
private const val TOTAL = 5L

private val FIRST = QuoteDto(id = 1, quotedText = "La pluie tombait.", novelId = NOVEL_ID, chapterId = CHAPTER_ID)
private val SECOND = QuoteDto(id = 2, quotedText = "Puis le silence.", novelId = NOVEL_ID, chapterId = CHAPTER_ID)
private val THIRD = QuoteDto(id = 3, quotedText = "Et la lune.", novelId = NOVEL_ID, chapterId = CHAPTER_ID)
private val DUNE = NovelQuoteCountDto(novelId = NOVEL_ID, novelTitle = "Dune", count = TOTAL)
private val DEFAULT_QUERY = mapOf("sort" to "recent", "days" to "0")

@OptIn(ExperimentalCoroutinesApi::class)
class MyQuotesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mapOf(
        0 to PageDto(content = listOf(FIRST, SECOND), page = 0, totalElements = TOTAL, totalPages = 2),
        1 to PageDto(content = listOf(SECOND, THIRD), page = 1, totalElements = TOTAL, totalPages = 2),
    )
    private var anchors: Map<Long, QuoteAnchorDto> = emptyMap()
    private val listings = mutableListOf<Pair<Map<String, String>, Int>>()
    private val deletedIds = mutableListOf<Long>()
    private var countRequests = 0

    private val quoteApi = FakeQuoteApi().apply {
        onList = { filters, page ->
            listings += filters to page
            pages[page] ?: PageDto()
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
        val state = createViewModel().state.value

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

        viewModel.loadMore()
        viewModel.loadMore()

        assertEquals(listOf(FIRST, SECOND, THIRD), viewModel.state.value.quotes)
        assertTrue(viewModel.state.value.endReached)
        assertEquals(listOf(0, 1), listings.map { it.second })
    }

    @Test
    fun typingSearchesOnlyTheQueryTheReaderStopsOn() = runTest {
        val viewModel = createViewModel()

        viewModel.setSearch("l")
        viewModel.setSearch("lu")
        viewModel.setSearch("lune")
        advanceTimeBy(SEARCH_DEBOUNCE_MILLISECONDS - 1)
        runCurrent()
        assertEquals(1, listings.size)

        advanceUntilIdle()
        assertEquals(listOf(DEFAULT_QUERY, DEFAULT_QUERY + ("q" to "lune")), listings.map { it.first })
    }

    @Test
    fun aNewCriterionReloadsFromTheFirstPageAndAnUnchangedOneDoesNot() = runTest {
        val viewModel = createViewModel()
        viewModel.loadMore()

        viewModel.setFilters(QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest))
        viewModel.setFilters(QuoteFilters(novelId = NOVEL_ID, sort = QuoteSort.Oldest))

        val expected = mapOf("novelId" to "4", "sort" to "oldest", "days" to "0") to 0
        assertEquals(expected, listings.last())
        assertEquals(3, listings.size)
    }

    @Test
    fun aSlowAnswerToEarlierCriteriaNeverReplacesTheCurrentList() = runTest {
        val oldestAnswer = CompletableDeferred<PageDto<QuoteDto>>()
        quoteApi.onList = { filters, _ ->
            if (filters["sort"] == "oldest") oldestAnswer.await() else PageDto(listOf(FIRST), totalPages = 1)
        }
        val viewModel = createViewModel()

        viewModel.setFilters(QuoteFilters(sort = QuoteSort.Oldest))
        viewModel.setFilters(QuoteFilters())
        oldestAnswer.complete(PageDto(listOf(THIRD), totalPages = 1))

        assertEquals(QuoteFilters(), viewModel.state.value.filters)
        assertEquals(listOf(FIRST), viewModel.state.value.quotes)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun clearingEverythingDropsTheSearchAlongWithTheCriteria() = runTest {
        val viewModel = createViewModel()
        viewModel.setFilters(QuoteFilters(period = QuotePeriod.Week))
        viewModel.setSearch("pluie")

        viewModel.clearAll()
        advanceUntilIdle()

        assertEquals(QuoteFilters(), viewModel.state.value.filters)
        assertEquals("", viewModel.state.value.search)
        assertEquals(DEFAULT_QUERY to 0, listings.last())
    }

    @Test
    fun deletingAQuoteRemovesItAndRefreshesTheCounts() = runTest {
        val viewModel = createViewModel()

        viewModel.delete(FIRST)

        assertEquals(listOf(SECOND), viewModel.state.value.quotes)
        assertEquals(TOTAL - 1, viewModel.state.value.total)
        assertEquals(listOf(FIRST.id), deletedIds)
        assertEquals(2, countRequests)
    }

    @Test
    fun aLivePassageOpensOnceAndADeadOneIsReported() = runTest {
        val liveAnchor = QuoteAnchorDto(alive = true, blockIndex = BLOCK_INDEX, CHAPTER_ID, NOVEL_ID)
        val deadAnchor = QuoteAnchorDto(alive = false, chapterId = CHAPTER_ID, novelId = NOVEL_ID)
        anchors = mapOf(FIRST.id to liveAnchor, SECOND.id to deadAnchor)
        val viewModel = createViewModel()

        viewModel.state.test {
            skipItems(1)

            viewModel.openPassage(FIRST)
            assertEquals(PassageTarget(NOVEL_ID, CHAPTER_ID, BLOCK_INDEX), awaitItem().navigateTo)

            viewModel.navigationHandled()
            assertNull(awaitItem().navigateTo)

            viewModel.openPassage(SECOND)
            val reported = awaitItem()
            assertEquals(DEAD_PASSAGE_MESSAGE, reported.actionError)
            assertNull(reported.navigateTo)
        }
    }

    @Test
    fun aFailedLoadShowsWhyInsteadOfTheList() = runTest {
        quoteApi.onList = { _, _ -> throw IOException("timeout") }

        val state = createViewModel().state.value

        assertEquals("Impossible de joindre le serveur. Vérifie ta connexion.", state.error)
        assertFalse(state.isLoading)
        assertTrue(state.quotes.isEmpty())
    }
}
