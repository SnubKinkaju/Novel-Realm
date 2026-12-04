package com.novelrealm.mobile.ui.history

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.library.FakeHistoryApi
import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.library.HistoryRepository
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

    private val pages = mutableMapOf<Int, PageDto<HistoryEntryDto>>()
    private var pending: CompletableDeferred<PageDto<HistoryEntryDto>>? = null
    private var failing = false
    private val requestedPages = mutableListOf<Int>()
    private val clearedNovels = mutableListOf<Long>()

    private val historyApi = FakeHistoryApi().apply {
        onGetHistory = { page ->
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

        viewModel.state.test {
            assertEquals(HistoryUiState(), awaitItem())

            viewModel.refresh()

            val loaded = HistoryUiState(isLoading = false, entries = listOf(entry(DUNE_ID, chapterId = 10)))
            assertEquals(loaded, awaitItem())
        }
    }

    @Test
    fun theEntriesShownStayWhileTheyReload() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.refresh()

        val reload = CompletableDeferred<PageDto<HistoryEntryDto>>()
        pending = reload

        viewModel.refresh()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(listOf(entry(DUNE_ID, chapterId = 10)), viewModel.state.value.entries)
        reload.complete(page(entry(HYPERION_ID, chapterId = 20), number = 0))
        assertEquals(listOf(entry(HYPERION_ID, chapterId = 20)), viewModel.state.value.entries)
    }

    @Test
    fun aFailedRefreshSaysWhy() = runTest {
        failing = true

        viewModel.refresh()

        assertEquals(UNREACHABLE_SERVER, viewModel.state.value.error)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun theNextPageFollowsTheFirstUntilTheLast() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        pages[1] = page(entry(HYPERION_ID, chapterId = 20), number = 1)
        viewModel.refresh()

        viewModel.loadMore()
        viewModel.loadMore()

        assertEquals(listOf(0, 1), requestedPages)
        assertEquals(
            listOf(entry(DUNE_ID, chapterId = 10), entry(HYPERION_ID, chapterId = 20)),
            viewModel.state.value.entries,
        )

        assertTrue(viewModel.state.value.endReached)
    }

    @Test
    fun clearingANovelRemovesEachOfItsEntries() = runTest {
        pages[0] = page(
            entry(DUNE_ID, chapterId = 10),
            entry(HYPERION_ID, chapterId = 20),
            entry(DUNE_ID, chapterId = 11),
            number = 0,
        )

        viewModel.refresh()

        viewModel.clearNovel(DUNE_ID)

        assertEquals(listOf(DUNE_ID), clearedNovels)
        assertEquals(listOf(entry(HYPERION_ID, chapterId = 20)), viewModel.state.value.entries)
    }

    @Test
    fun aFailedClearKeepsTheHistory() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.refresh()
        failing = true

        viewModel.clearAll()
        viewModel.clearNovel(DUNE_ID)

        assertEquals(listOf(entry(DUNE_ID, chapterId = 10)), viewModel.state.value.entries)
    }

    @Test
    fun clearingEverythingEmptiesTheHistoryAndStopsThePages() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.refresh()

        viewModel.clearAll()
        viewModel.loadMore()

        assertEquals(emptyList<HistoryEntryDto>(), viewModel.state.value.entries)
        assertEquals(listOf(0), requestedPages)
    }

    private fun failIfOffline() {
        if (failing) throw IOException("timeout")
    }

    private fun entry(novelId: Long, chapterId: Long) =
        HistoryEntryDto(chapterId = chapterId, chapterNumber = 1, novelId = novelId, novelTitle = "Roman $novelId")

    private fun page(vararg entries: HistoryEntryDto, number: Int) =
        PageDto(content = entries.toList(), page = number, totalPages = TWO_PAGES)
}
