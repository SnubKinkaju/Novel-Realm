package com.novelrealm.mobile.feature.history

import app.cash.turbine.test
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.mobile.core.data.reading.FakeHistoryApi
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.data.reading.historyEntry
import com.novelrealm.mobile.core.data.reading.historyPage
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val DUNE_ID = 1L
private const val HYPERION_ID = 2L
private const val TWO_PAGES = 2
private const val UNREACHABLE_SERVER = "Impossible de joindre le serveur. Vérifie ta connexion."

class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mutableMapOf<Int, PageResponseHistoryEntryResponse>()
    private var pending: CompletableDeferred<PageResponseHistoryEntryResponse>? = null
    private var failing = false
    private val requestedPages = mutableListOf<Int>()
    private val clearedNovels = mutableListOf<Long>()

    private val historyApi = FakeHistoryApi().apply {
        onList = { page ->
            requestedPages += page
            failIfOffline()
            pending?.await() ?: pages.getValue(page)
        }

        onClearAll = { failIfOffline() }
        onClearNovel = { novelId ->
            failIfOffline()
            clearedNovels += novelId
        }
    }

    private val viewModel = HistoryViewModel(HistoryRepository(historyApi))

    @Test
    fun refreshingShowsTheFirstPage() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)

        viewModel.uiState.test {
            assertEquals(HistoryUiState(), awaitItem())

            viewModel.onAction(HistoryAction.Refresh)

            val loaded = HistoryUiState(isLoading = false, entries = listOf(entry(DUNE_ID, chapterId = 10)))
            assertEquals(loaded, awaitItem())
        }
    }

    @Test
    fun theEntriesShownStayWhileTheyReload() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.onAction(HistoryAction.Refresh)

        val reload = CompletableDeferred<PageResponseHistoryEntryResponse>()
        pending = reload

        viewModel.onAction(HistoryAction.Refresh)

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(listOf(entry(DUNE_ID, chapterId = 10)), viewModel.uiState.value.entries)
        reload.complete(page(entry(HYPERION_ID, chapterId = 20), number = 0))
        assertEquals(listOf(entry(HYPERION_ID, chapterId = 20)), viewModel.uiState.value.entries)
    }

    @Test
    fun aFailedRefreshSaysWhy() = runTest {
        failing = true

        viewModel.onAction(HistoryAction.Refresh)

        assertEquals(UNREACHABLE_SERVER, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun theNextPageFollowsTheFirstUntilTheLast() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        pages[1] = page(entry(HYPERION_ID, chapterId = 20), number = 1)
        viewModel.onAction(HistoryAction.Refresh)

        viewModel.onAction(HistoryAction.LoadMore)
        viewModel.onAction(HistoryAction.LoadMore)

        assertEquals(listOf(0, 1), requestedPages)
        assertEquals(
            listOf(entry(DUNE_ID, chapterId = 10), entry(HYPERION_ID, chapterId = 20)),
            viewModel.uiState.value.entries,
        )

        assertTrue(viewModel.uiState.value.endReached)
    }

    @Test
    fun clearingANovelRemovesEachOfItsEntries() = runTest {
        pages[0] = page(
            entry(DUNE_ID, chapterId = 10),
            entry(HYPERION_ID, chapterId = 20),
            entry(DUNE_ID, chapterId = 11),
            number = 0,
        )

        viewModel.onAction(HistoryAction.Refresh)

        viewModel.onAction(HistoryAction.ClearNovel(DUNE_ID))

        assertEquals(listOf(DUNE_ID), clearedNovels)
        assertEquals(listOf(entry(HYPERION_ID, chapterId = 20)), viewModel.uiState.value.entries)
    }

    @Test
    fun aFailedClearKeepsTheHistory() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.onAction(HistoryAction.Refresh)
        failing = true

        viewModel.onAction(HistoryAction.ClearAll)
        viewModel.onAction(HistoryAction.ClearNovel(DUNE_ID))

        assertEquals(listOf(entry(DUNE_ID, chapterId = 10)), viewModel.uiState.value.entries)
    }

    @Test
    fun clearingEverythingEmptiesTheHistoryAndStopsThePages() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.onAction(HistoryAction.Refresh)

        viewModel.onAction(HistoryAction.ClearAll)
        viewModel.onAction(HistoryAction.LoadMore)

        assertEquals(emptyList<HistoryEntryResponse>(), viewModel.uiState.value.entries)
        assertEquals(listOf(0), requestedPages)
    }

    private fun failIfOffline() {
        if (failing) throw IOException("timeout")
    }

    private fun entry(novelId: Long, chapterId: Long) = historyEntry(chapterId = chapterId, novelId = novelId)

    private fun page(vararg entries: HistoryEntryResponse, number: Int) =
        historyPage(entries.toList(), number = number, totalPages = TWO_PAGES)
}
