package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.history.HISTORY_FRESH_MILLIS
import com.novelrealm.mobile.core.data.history.HiddenReading
import com.novelrealm.mobile.core.data.history.HistorySnapshotStore
import com.novelrealm.mobile.core.data.history.HistoryVisibilityStore
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.mobile.core.data.reading.FakeHistoryApi
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.core.data.reading.historyEntry
import com.novelrealm.mobile.core.data.reading.historyPage
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

private const val DUNE_ID = 1L
private const val HYPERION_ID = 2L
private const val TWO_PAGES = 2

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val pages = mutableMapOf<Int, PageResponseHistoryEntryResponse>()
    private var pending: CompletableDeferred<PageResponseHistoryEntryResponse>? = null
    private var failing = false
    private val requestedPages = mutableListOf<Int>()
    private val clearedNovels = mutableListOf<Long>()
    private var clearedAll = 0

    private val historyApi = FakeHistoryApi().apply {
        onList = { page ->
            requestedPages += page
            failIfOffline()
            pending?.await() ?: pages.getValue(page)
        }

        onClearAll = {
            failIfOffline()
            clearedAll++
        }

        onClearNovel = { novelId ->
            failIfOffline()
            clearedNovels += novelId
        }
    }

    private var now = 0L
    private var readings = 0L
    private val snapshots by lazy {
        HistorySnapshotStore(folder.root, { 1L }, Json, UnconfinedTestDispatcher(), { readings }, { now })
    }

    private val repository = HistoryRepository(historyApi)
    private val libraryApi = FakeLibraryEntryApi()
    private val hidden = mutableMapOf<Long, String>()
    private var canHide = true
    private var hiddenLoad: CompletableDeferred<Unit>? = null

    private val hiddenStore = object : HistoryVisibilityStore {
        override suspend fun load(): Map<Long, String> {
            hiddenLoad?.await()

            return hidden.toMap()
        }

        override suspend fun hide(id: Long, readAt: String): HiddenReading? {
            if (canHide) hidden[id] = readAt

            return HiddenReading(1, id, readAt).takeIf { canHide }
        }

        override suspend fun restore(reading: HiddenReading): Boolean {
            hidden.remove(reading.chapterId, reading.readAt)

            return true
        }
    }

    private fun model() = HistoryViewModel(repository, snapshots, LibraryRepository(libraryApi), hiddenStore)

    private val viewModel by lazy { model() }

    @Test
    fun refreshingShowsTheFirstPage() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)

        viewModel.onAction(HistoryAction.Refresh)
        assertEquals(listOf(entry(DUNE_ID, 10)), viewModel.uiState.value.visibleEntries)
        assertEquals(emptySet<Long>(), viewModel.uiState.value.libraryIds)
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

        assertEquals(UiText.Resource(R.string.error_network_unreachable_message), viewModel.uiState.value.error)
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
    fun returningFromALaterDayReconcilesTheLoadedPagesAndKeepsThatDayAvailable() = runTest {
        val older = entry(HYPERION_ID, chapterId = 20)
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        pages[1] = page(older, number = 1)
        viewModel.onAction(HistoryAction.Refresh)
        viewModel.onAction(HistoryAction.LoadMore)

        val newest = entry(DUNE_ID, chapterId = 11)
        pages[0] = page(newest, number = 0)
        viewModel.onAction(HistoryAction.Refresh)

        assertEquals(listOf(newest, older), viewModel.uiState.value.entries)
        assertEquals(listOf(0, 1, 0, 1), requestedPages)
    }

    private fun loadJournal() {
        pages[0] = historyPage(listOf(entry(DUNE_ID, 10), entry(DUNE_ID, 11), entry(HYPERION_ID, 20)))
        viewModel.onAction(HistoryAction.Refresh)
    }

    @Test
    fun cancellingAnEntryLeavesEveryChapterIntact() = runTest {
        loadJournal()
        viewModel.onAction(HistoryAction.AskClearEntry(10))
        assertEquals(HistoryDeletion.Entry(10), viewModel.uiState.value.deletion)
        viewModel.onAction(HistoryAction.CancelClear)
        viewModel.onAction(HistoryAction.ConfirmClear())
        assertEquals(3, viewModel.uiState.value.visibleEntries.size)
        assertTrue(hidden.isEmpty())
        assertTrue(clearedNovels.isEmpty())
    }

    @Test
    fun uncheckedRemovalRemembersOnlyThisReadingTime() = runTest {
        loadJournal()
        viewModel.onAction(HistoryAction.Hide(10, entry(DUNE_ID, 10).readAt))

        val kept = listOf(entry(DUNE_ID, 11), entry(HYPERION_ID, 20))
        assertEquals(kept, viewModel.uiState.value.visibleEntries)
        assertEquals(kept, model().uiState.value.visibleEntries)
        assertTrue(clearedNovels.isEmpty())
        assertEquals(0, clearedAll)

        val reread = entry(DUNE_ID, 10).copy(readAt = "2026-04-02T12:00:00Z")
        pages[0] = historyPage(listOf(reread) + kept)
        viewModel.onAction(HistoryAction.Refresh)

        val removal = viewModel.uiState.value.removals.single()
        viewModel.onAction(HistoryAction.Resolve(removal, true))
        assertEquals(reread, viewModel.uiState.value.visibleEntries.first())
        assertTrue(hidden.isEmpty())
    }

    @Test
    fun checkedRemovalClearsJustTheSelectedNovel() = runTest {
        loadJournal()
        viewModel.onAction(HistoryAction.AskClearEntry(10))
        viewModel.onAction(HistoryAction.ConfirmClear(wholeNovel = true))
        assertEquals(listOf(DUNE_ID), clearedNovels)
        assertEquals(listOf(entry(HYPERION_ID, 20)), viewModel.uiState.value.visibleEntries)
        assertEquals(0, clearedAll)
    }

    @Test
    fun globalRemovalNeedsItsOwnConfirmation() = runTest {
        loadJournal()
        viewModel.onAction(HistoryAction.AskClearAll)
        assertEquals(HistoryDeletion.All, viewModel.uiState.value.deletion)
        assertEquals(0, clearedAll)
        viewModel.onAction(HistoryAction.ConfirmClear())
        viewModel.onAction(HistoryAction.ConfirmClear())
        assertEquals(1, clearedAll)
        assertTrue(viewModel.uiState.value.visibleEntries.isEmpty())
        assertTrue(viewModel.uiState.value.endReached)
    }

    @Test
    fun aFailedLocalDismissalKeepsTheEntryAndDialog() = runTest {
        loadJournal()
        canHide = false
        viewModel.onAction(HistoryAction.Hide(10, entry(DUNE_ID, 10).readAt))
        assertEquals(3, viewModel.uiState.value.visibleEntries.size)
        assertTrue(viewModel.uiState.value.deletion == null)
        assertFalse(viewModel.uiState.value.deleting)
        assertTrue(viewModel.uiState.value.error != null)
    }

    @Test
    fun aFailedRemoteRemovalCanBeRetriedInPlace() = runTest {
        loadJournal()
        failing = true
        viewModel.onAction(HistoryAction.AskClearEntry(10))
        viewModel.onAction(HistoryAction.ConfirmClear(true))
        assertEquals(UiText.Resource(R.string.error_network_unreachable_message), viewModel.uiState.value.error)
        assertEquals(3, viewModel.uiState.value.visibleEntries.size)
        failing = false
        viewModel.onAction(HistoryAction.ConfirmClear(true))
        assertEquals(listOf(DUNE_ID), clearedNovels)
    }

    @Test
    fun libraryMembershipIsSharedByAllRowsOfOneNovel() = runTest {
        val added = mutableListOf<Long>()
        libraryApi.onList = { listOf(libraryEntry(followedNovel(HYPERION_ID))) }
        libraryApi.onAdd = {
            added += it.novelId
            libraryEntry(followedNovel(it.novelId))
        }

        loadJournal()
        assertEquals(setOf(HYPERION_ID), viewModel.uiState.value.libraryIds)
        viewModel.onAction(HistoryAction.AddToLibrary(DUNE_ID))
        viewModel.onAction(HistoryAction.AddToLibrary(DUNE_ID))
        assertEquals(listOf(DUNE_ID), added)
        assertEquals(setOf(DUNE_ID, HYPERION_ID), viewModel.uiState.value.libraryIds)
    }

    @Test
    fun offlineRestorationKeepsThePreviouslyLoadedPage() = runTest {
        loadJournal()

        val restored = model()
        restored.onAction(HistoryAction.Disconnected)
        restored.onAction(HistoryAction.LoadMore)
        assertTrue(restored.uiState.value.isOffline)
        assertEquals(3, restored.uiState.value.visibleEntries.size)
        assertEquals(listOf(0), requestedPages)
    }

    @Test
    fun aReturnWithinTheWindowAsksForNoPage() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.onAction(HistoryAction.Resume)

        now += HISTORY_FRESH_MILLIS - 1
        viewModel.onAction(HistoryAction.Resume)
        assertEquals(listOf(0), requestedPages)

        now += 1
        viewModel.onAction(HistoryAction.Resume)
        assertEquals(listOf(0, 0), requestedPages)
    }

    @Test
    fun aReadingRecordedSinceTheLastLoadMakesTheReturnReload() = runTest {
        pages[0] = page(entry(DUNE_ID, chapterId = 10), number = 0)
        viewModel.onAction(HistoryAction.Resume)

        readings++
        viewModel.onAction(HistoryAction.Resume)

        assertEquals(listOf(0, 0), requestedPages)
    }

    @Test
    fun aNewVisitDrawsTheLastFirstPageBeforeAskingForIt() = runTest {
        loadJournal()

        val next = model()

        assertEquals(3, next.uiState.value.visibleEntries.size)
        assertFalse(next.uiState.value.isLoading)
        assertEquals(listOf(0), requestedPages)
    }

    @Test
    fun aHistoryEmptiedElsewhereStaysEmptyWhenTheServerAnswersBeforeTheDisk() = runTest {
        snapshots.write(listOf(entry(DUNE_ID, chapterId = 10)))

        val disk = CompletableDeferred<Unit>()
        hiddenLoad = disk
        pages[0] = historyPage(emptyList())

        viewModel.onAction(HistoryAction.Resume)
        disk.complete(Unit)

        assertEquals(emptyList<HistoryEntryResponse>(), viewModel.uiState.value.entries)
    }

    @Test
    fun hidingTheOnlyShownReadingOfANovelShowsItsPreviousOne() = runTest {
        val previous = entry(HYPERION_ID, chapterId = 19).copy(readAt = "2025-12-31T08:30:00Z")
        historyApi.onNovel = { historyPage(listOf(entry(HYPERION_ID, 20), previous)) }
        loadJournal()

        viewModel.onAction(HistoryAction.Hide(20, entry(HYPERION_ID, 20).readAt))

        assertEquals(previous, historyMatches(viewModel.uiState.value.visibleEntries, null).last())
    }

    private fun failIfOffline() {
        if (failing) throw IOException("timeout")
    }

    private fun entry(novelId: Long, chapterId: Long) = historyEntry(chapterId = chapterId, novelId = novelId)

    private fun page(vararg entries: HistoryEntryResponse, number: Int) =
        historyPage(entries.toList(), number = number, totalPages = TWO_PAGES)
}
