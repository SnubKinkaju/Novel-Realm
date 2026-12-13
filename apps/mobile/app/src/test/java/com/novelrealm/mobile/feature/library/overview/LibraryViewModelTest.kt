package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.LibraryEntryResponse
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.NoLibrarySnapshots
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.net.HttpURLConnection.HTTP_CONFLICT
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class LibraryViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()
    private val display = LibraryDisplayStore(InMemorySharedPreferences())
    private val categories = FakeCategoryApi()
    private val entries = FakeLibraryEntryApi()
    private val progress = FakeChapterProgressApi()
    private val browse = LibraryBrowseRepository(api, api, api, api::resume)
    private val filing = ShelfFilingRepository(api, api, api, categories)
    private val model by lazy {
        LibraryViewModel(
            browse, filing,
            display,
            NoLibrarySnapshots,
            LibraryRepository(entries),
            ProgressRepository(progress),
        )
    }

    private val selected = listOf(SelectedEntryRequest("member", 12))

    @Test
    fun selectAllSpansEveryPageAndSendsMarksInServerSizedBatches() = runTest {
        val ids = (1L..105L).toList()
        val rows = ids.map {
            LibraryItemResponse("date", emptyList(), "member", followedNovel(it), 0, ReadingStatus.READING, 2)
        }

        api.pages = rows.chunked(30)
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(1))
        model.onAction(LibraryAction.SelectScope(invert = false))
        assertEquals(ids.toSet(), model.uiState.value.selection)

        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(model.uiState.value.selection.toList())))
        assertEquals(listOf(ids.take(100), ids.drop(100)), api.markBatches)
        assertEquals(emptySet<Long>(), model.uiState.value.selection)
    }

    @Test
    fun refreshLoadsTheAccountOrderAndCountsAlongWithThePage() = runTest {
        model.onAction(LibraryAction.Refresh)
        assertEquals(api.summary, model.uiState.value.summary)
        assertEquals(2L, model.uiState.value.result?.statusCounts?.get("PAUSED"))
        assertEquals(ShelfScopeType.UNCATEGORIZED, model.uiState.value.criteria.scope)
    }

    @Test
    fun disappearingScopesReturnToTheFirstCategoryPreservingTheSearch() = runTest {
        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.CATEGORY,
            categoryId = 99L, query = "Dune")))
        model.onAction(LibraryAction.Refresh)
        assertEquals(ShelfScopeType.UNCATEGORIZED, model.uiState.value.criteria.scope)
        assertEquals("Dune", api.query)

        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.UNCATEGORIZED)))
        api.summary = api.summary.copy(uncategorizedCount = 0)
        model.onAction(LibraryAction.Refresh)
        assertEquals(ShelfScopeType.CATEGORY, model.uiState.value.criteria.scope)
    }

    @Test
    fun aFailedPageCanBeLoadedAgainAndADeletedLastPageReturnsToTheFirst() = runTest {
        api.fail = true
        model.onAction(LibraryAction.Browse(LibraryCriteria(page = 2)))
        assertNotNull(model.uiState.value.error)
        api.fail = false
        model.onAction(LibraryAction.Refresh)
        assertEquals(0, model.uiState.value.criteria.page)
        assertNull(model.uiState.value.error)
    }

    @Test
    fun reorderingAndCreatingUseTheAccountShelfVersion() = runTest {
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.MoveShelf(7, 3))
        assertEquals(listOf(7L, 3L), api.move?.categoryIds)
        assertEquals("order", api.move?.expectedShelfVersion)
        model.onAction(LibraryAction.CreateShelf(" "))
        assertNull(api.created)
        model.onAction(LibraryAction.CreateShelf("Voyages"))
        assertEquals("Voyages" to "order", api.created)
    }

    @Test
    fun anAdditionPreferenceIsStoredForTheAccount() = runTest {
        val value = ShelfPreferenceResponse(3, ShelfDestinationType.CATEGORY)
        model.onAction(LibraryAction.ChooseDestination(value))
        assertEquals(value, model.uiState.value.preference)
    }

    @Test
    fun filingAndRemovalCarryTheMembershipVersionsAndOnlyChangedShelves() = runTest {
        val item = LibraryItemResponse("date", listOf(3), "member", followedNovel(12), 0, ReadingStatus.READING, 3)
        api.pages = listOf(listOf(item))
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(12L))
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.File(selected, listOf(7), listOf(3))))
        assertEquals(selected, api.file?.propertyEntries)
        assertEquals(listOf(7L), api.file?.presentCategoryIds)
        assertEquals(listOf(3L), api.file?.absentCategoryIds)
        model.onAction(LibraryAction.Select(12L))
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(selected)))
        assertEquals(selected, api.removed?.propertyEntries)
    }

    @Test
    fun filingOffersUndoOnlyWhenTheNovelLeavesTheVisibleShelf() = runTest {
        val item = LibraryItemResponse("date", listOf(3), "member", followedNovel(12), 0, ReadingStatus.READING, 3)
        api.pages = listOf(listOf(item))
        api.filedItems = listOf(item.copy(categoryIds = listOf(7), membershipVersion = "moved"))

        val move = LibraryAction.ApplyBatch(LibrarySelectionAction.File(selected, listOf(7), listOf(3)))
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(12))
        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 7)))
        model.onAction(LibraryAction.Select(12))
        model.onAction(move)
        assertNull(model.uiState.value.message)

        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3)))
        model.onAction(LibraryAction.Select(12))
        model.onAction(move)

        val notice = model.uiState.value.notices.single()
        assertEquals(UiText.Plural(R.plurals.library_moved_novels_message, 1), notice.text)
        model.onAction(LibraryAction.ResolveNotice(notice.id, true))
        assertEquals(listOf(3L), api.file?.presentCategoryIds)
        assertEquals(listOf(7L), api.file?.absentCategoryIds)
    }

    @Test
    fun bothMarkCommandsApplyWithoutNoticesAndOnlyClearCurrentlyReadChapters() = runTest {
        progress.onNovelProgress = { listOf(ChapterProgressResponse(1, true, "date", 85),
            ChapterProgressResponse(2, false, "date", 40)) }
        api.previewUnread = 2

        var cleared = emptyList<Long>()
        progress.onSetReadBatch = {
            if (!it.read) cleared = it.chapterIds

            emptyList()
        }

        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(listOf(12))))
        assertEquals("preview", api.marked?.version)
        assertEquals(listOf(12L), api.marked?.novelIds)
        assertEquals(true, model.uiState.value.notices.isEmpty())

        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(listOf(12), read = false)))
        assertEquals(listOf(1L), cleared)
        assertEquals(true, model.uiState.value.notices.isEmpty())
    }

    @Test
    fun undoingRemovalRestoresTheReadingStatusAndOnlyTheOriginalShelves() = runTest {
        val original = LibraryItemResponse("date", listOf(3), "member", followedNovel(12), 1, ReadingStatus.PAUSED, 4)
        api.pages = listOf(listOf(original))

        var status: ReadingStatus? = null
        var additions = 0
        entries.onAdd = {
            additions++
            status = it.status
            LibraryEntryResponse("later", original.novel, original.status)
        }

        api.restored = original.copy(addedAt = "later", membershipVersion = "new", categoryIds = emptyList())
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(12L))
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(selected)))

        assertEquals(selected, api.removed?.propertyEntries)

        val notice = model.uiState.value.notices.single()
        api.failRestoreLookup = true
        model.onAction(LibraryAction.ResolveNotice(notice.id, true))

        val retry = model.uiState.value.notices.single()
        assertEquals(true, retry.retry)
        api.failRestoreLookup = false
        model.onAction(LibraryAction.ResolveNotice(retry.id, true))
        assertEquals(1, additions)
        assertEquals(ReadingStatus.PAUSED, status)
        assertEquals(listOf(SelectedEntryRequest("new", 12L)), api.file?.propertyEntries)
        assertEquals(listOf(3L), api.file?.presentCategoryIds)
    }

    @Test
    fun anEmptyShelfIsDeletedImmediatelyAndUndoRestoresItsPlace() = runTest {
        api.summary = api.summary.copy(categories = api.shelves.reversed())
        categories.onDelete = { id, onlyIfEmpty ->
            assertEquals(true, onlyIfEmpty)
            api.summary = api.summary.copy(categories = api.summary.categories.filterNot { it.id == id })
        }

        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.DeleteShelf(7))

        val notice = model.uiState.value.notices.single()

        assertEquals(listOf("Alpha"), api.summary.categories.map { it.name })
        api.failReorder = true
        model.onAction(LibraryAction.ResolveNotice(notice.id, true))
        assertEquals(listOf("Alpha", "Beta"), api.summary.categories.map { it.name })

        val retry = model.uiState.value.notices.single()
        api.failReorder = false
        model.onAction(LibraryAction.ResolveNotice(retry.id, true))
        assertEquals(listOf("Beta", "Alpha"), api.summary.categories.map { it.name })
    }

    @Test
    fun anOccupiedShelfRequiresAnExplicitDeletion() = runTest {
        var removed: Long? = null
        categories.onDelete = { id, onlyIfEmpty ->
            if (onlyIfEmpty == true) {
                throw HttpException(Response.error<Unit>(HTTP_CONFLICT, "".toResponseBody()))
            }

            removed = id
        }

        val occupied = api.summary
        api.summary = occupied.copy(categories = occupied.categories.map { it.copy(count = 0) })
        model.onAction(LibraryAction.Refresh)
        api.summary = occupied
        model.onAction(LibraryAction.DeleteShelf(3))

        assertNull(removed)
        assertEquals(occupied, model.uiState.value.summary)
        assertNotNull(model.uiState.value.shelfError)
        model.onAction(LibraryAction.DeleteShelf(3, confirmedOccupied = true))
        assertEquals(3L, removed)
    }

    @Test
    fun aRefusedRemovalKeepsTheNovelSelectedForRetry() = runTest {
        val novel = followedNovel(12)
        val item = LibraryItemResponse("date", listOf(3), "member", novel, 0, ReadingStatus.READING, 3)
        api.pages = listOf(listOf(item))
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(novel.id))
        api.refuseRemoval = true
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(selected)))

        val state = model.uiState.value
        assertEquals(listOf(item), state.selectedItems)
        assertEquals(listOf(item), state.items)
        assertNotNull(state.message)
        assertNull(api.removed)
    }

    @Test
    fun aStaleSelectionCannotRemoveANovelWithoutItsUndoSnapshot() = runTest {
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(selected)))

        assertNull(api.removed)
        assertEquals(UiText.Resource(R.string.library_selection_changed_message), model.uiState.value.message)
    }

    @Test
    fun aSelectionWithNoUnreadChaptersNeedsNoConfirmationOrWrite() = runTest {
        api.previewUnread = 0
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Mark(listOf(12))))

        val state = model.uiState.value
        assertNull(state.message)
        assertEquals(true, state.notices.isEmpty())
        assertNull(api.marked)
    }

    @Test
    fun aSuccessfulBatchClearsTheSelectionAndSaysWhatChanged() = runTest {
        val item = LibraryItemResponse("date", listOf(3), "member", followedNovel(12), 0, ReadingStatus.READING, 3)
        api.pages = listOf(listOf(item))
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(12L))
        model.onAction(LibraryAction.ApplyBatch(LibrarySelectionAction.Remove(selected)))
        assertEquals(emptySet<Long>(), model.uiState.value.selection)
        assertEquals(UiText.Plural(R.plurals.library_removed_novels_message, 1), model.uiState.value.message)
        model.onAction(LibraryAction.DismissMessage)
        assertNull(model.uiState.value.message)
    }

    @Test
    fun anotherTabDropsTheSelectionAndAMovedShelfTakesItsNewPlace() = runTest {
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Select(12L))
        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3)))
        assertEquals(emptySet<Long>(), model.uiState.value.selection)
        model.onAction(LibraryAction.MoveShelf(7, 3))
        assertEquals(listOf(7L, 3L), model.uiState.value.summary?.categories?.map { it.id })
    }

    @Test
    fun theDisplayIsKeptOnTheDevice() = runTest {
        val list = LibraryDisplay(layout = LibraryLayout.LIST, unreadBadge = false)
        model.onAction(LibraryAction.ChangeDisplay(list))
        assertEquals(list, model.uiState.value.display)
        assertEquals(list, display.read())
    }

    @Test
    fun aPaginationRetryAndRefreshRetainTheSecondPageAndItsSelection() = runTest {
        val first = LibraryItemResponse("date", emptyList(), "one", followedNovel(1), 0, ReadingStatus.READING, 3)
        val second = first.copy(novel = followedNovel(2))
        api.pages = listOf(listOf(first), listOf(second))
        model.onAction(LibraryAction.Refresh)
        api.failPage = 1
        model.onAction(LibraryAction.LoadMore)

        assertEquals(listOf(first), model.uiState.value.items)
        assertNotNull(model.uiState.value.pageError)
        api.failPage = null
        model.onAction(LibraryAction.LoadMore)
        model.onAction(LibraryAction.Select(2L))
        model.onAction(LibraryAction.Refresh)

        assertEquals(listOf(first, second), model.uiState.value.items)
        assertEquals(setOf(2L), model.uiState.value.selection)
        assertEquals(1, model.uiState.value.criteria.page)
    }

    @Test
    fun anOfflineRefreshKeepsTheLastSuccessfulShelf() = runTest {
        model.onAction(LibraryAction.Refresh)

        val retained = model.uiState.value.result
        api.fail = true
        model.onAction(LibraryAction.Refresh)

        assertEquals(true, model.uiState.value.offline)
        assertEquals(retained, model.uiState.value.result)
        assertEquals(false, model.uiState.value.refreshing)
    }

    @Test
    fun choosingNovelsForAnEmptyShelfReturnsToThatShelfOnCancel() = runTest {
        model.onAction(LibraryAction.Refresh)
        model.onAction(LibraryAction.Browse(LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 7L)))
        model.onAction(LibraryAction.ChooseNovels(7L))

        assertEquals(7L, model.uiState.value.filingShelfId)
        assertEquals(ShelfScopeType.ALL, api.scope)
        assertEquals(true, model.uiState.value.selecting)

        model.onAction(LibraryAction.EndSelection)
        assertEquals(7L, model.uiState.value.criteria.categoryId)
        assertEquals(ShelfScopeType.CATEGORY, api.scope)
        assertEquals(false, model.uiState.value.selecting)
    }
}
