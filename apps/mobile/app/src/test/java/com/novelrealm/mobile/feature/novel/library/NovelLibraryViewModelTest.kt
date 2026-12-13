package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.client.api.LibraryBatchApi
import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.api.ShelfOrderApi
import com.novelrealm.client.api.ShelfPreferenceApi
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.RemovalRequest
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfOrderRequest
import com.novelrealm.client.model.ShelfPlacementRequest
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.client.model.ShelfVersionRequest
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

private val Novel = followedNovel(id = 1L, title = "Dune")
private val Item = LibraryItemResponse("2026-01-01", emptyList(), "member", Novel, 0, ReadingStatus.PLAN_TO_READ, 12)
private val Summary = ShelfSummaryResponse(1L, listOf(ShelfRowResponse(0, 5, "Favoris", 0)), "shelves", 1, 12)

class NovelLibraryViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private var current: LibraryItemResponse? = null
    private var failure: Exception? = null
    private var loseReply = false
    private val writes = mutableListOf<FilingRequest>()
    private val filing = object : LibraryFilingApi {
        override suspend fun get(novelId: Long) = current ?: throw HttpException(Response.error<Any>(404,
            "".toResponseBody()))

        override suspend fun add(novelId: Long, filingRequest: FilingRequest): LibraryItemResponse {
            failure?.let { throw it }
            writes += filingRequest

            return (current ?: Item).copy(categoryIds = filingRequest.placement?.categoryIds.orEmpty()).also {
                current = it

                if (loseReply) throw IOException("reply lost")
            }
        }

        override suspend fun replace(novelId: Long, filingRequest: FilingRequest) = add(novelId, filingRequest)
    }

    private val order = object : ShelfOrderApi {
        override suspend fun summary() = Summary

        override suspend fun byName(name: String,
            shelfVersionRequest: ShelfVersionRequest) = error("Unexpected shelf creation")

        override suspend fun reorder(shelfOrderRequest: ShelfOrderRequest) = error("Unexpected reorder")
    }

    private val preferences = object : ShelfPreferenceApi {
        override suspend fun get() = error("Unexpected preference read")

        override suspend fun set(shelfPreferenceResponse: ShelfPreferenceResponse) = error("Unexpected write")
    }

    private val library = FakeLibraryEntryApi().apply {
        onUpdateStatus = { _, body ->
            current = requireNotNull(current).copy(status = body.status)
            libraryEntry(Novel, body.status)
        }
    }

    private val browseApi = LibraryScreenApiStub()
    private val batch = object : LibraryBatchApi by browseApi {
        override suspend fun remove(removalRequest: RemovalRequest) {
            browseApi.remove(removalRequest)
            current = null
        }
    }

    private val model by lazy { NovelLibraryViewModel(1L, LibraryRepository(library),
        ShelfFilingRepository(filing, order, preferences, FakeCategoryApi()),
        LibraryBrowseRepository(browseApi, batch, browseApi, browseApi::resume)) }

    @Test
    fun removalSendsTheMembershipVersionShownInThePicker() = runTest {
        current = Item.copy(categoryIds = listOf(5), status = ReadingStatus.PAUSED)
        model.onAction(NovelLibraryAction.Manage)
        model.onAction(NovelLibraryAction.RemoveFromLibrary)

        assertEquals(listOf(SelectedEntryRequest("member", Novel.id)), browseApi.removed?.propertyEntries)
        assertNull(current)
        assertFalse(model.uiState.value.picker)
    }

    @Test
    fun undoingAShelfRemovalPreservesAStatusChangedOnAnotherDevice() = runTest {
        current = Item.copy(categoryIds = listOf(5L))
        model.onAction(NovelLibraryAction.ApplyShelves(emptySet()))

        val change = requireNotNull(model.uiState.value.undo)
        current = Item.copy(status = ReadingStatus.COMPLETED)
        model.onAction(NovelLibraryAction.FinishNotice(change.id, true))

        assertEquals(ReadingStatus.COMPLETED, current?.status)
        assertEquals("COMPLETED", model.uiState.value.status)
        assertNotNull(model.uiState.value.error)
    }

    @Test
    fun loadsTheFollowAndItsOwnedMemberships() = runTest {
        current = Item.copy(status = ReadingStatus.PAUSED, categoryIds = listOf(5))
        assertEquals("PAUSED", model.uiState.value.status)
        assertEquals(setOf(5L), model.uiState.value.shelvedIds)
    }

    @Test
    fun oneTapUsesTheAccountDefaultAndCreatesAPlannedFollow() = runTest {
        model.onAction(NovelLibraryAction.Add)
        assertEquals(listOf(FilingRequest()), writes)
        assertEquals("PLAN_TO_READ", model.uiState.value.status)
        assertNull(model.uiState.value.notice)
    }

    @Test
    fun readdingAShelfClearsThePreviousRemovalNotice() = runTest {
        current = Item.copy(categoryIds = listOf(5L))
        model.onAction(NovelLibraryAction.ApplyShelves(emptySet()))

        val removal = requireNotNull(model.uiState.value.undo)
        model.onAction(NovelLibraryAction.ApplyShelves(setOf(5L)))
        model.onAction(NovelLibraryAction.FinishNotice(removal.id, true))

        assertEquals(listOf(5L), current?.categoryIds)
        assertNull(model.uiState.value.notice)
        assertNull(model.uiState.value.undo)
    }

    @Test
    fun onlyRemovingTheShelfOffersToRestoreIt() = runTest {
        current = Item
        model.onAction(NovelLibraryAction.Manage)
        model.onAction(NovelLibraryAction.ApplyShelves(setOf(5L)))
        assertNull(model.uiState.value.undo)
        assertNull(model.uiState.value.notice)
        model.onAction(NovelLibraryAction.ApplyShelves(emptySet()))

        val removal = requireNotNull(model.uiState.value.undo)
        assertEquals(UiText.Resource(R.string.novel_removed_from_shelf_message, listOf("Favoris")),
            model.uiState.value.notice)
        model.onAction(NovelLibraryAction.FinishNotice(removal.id, true))
        assertEquals(listOf(5L), current?.categoryIds)
        assertFalse(model.uiState.value.picker)
    }

    @Test
    fun undoingRemovalReinstatesShelvesAndReadingStatus() = runTest {
        val previous = Item.copy(status = ReadingStatus.PAUSED, categoryIds = listOf(5L))
        current = previous
        model.onAction(NovelLibraryAction.RemoveFromLibrary)

        assertNull(model.uiState.value.notice)
        assertNull(current)
        model.onAction(NovelLibraryAction.Add)
        assertEquals(previous, current)
        assertEquals(previous, model.uiState.value.entry)
    }

    @Test
    fun interruptedRestorationRetriesOnlyTheMissingStatus() = runTest {
        val original = Item.copy(status = ReadingStatus.PAUSED, categoryIds = listOf(5L))
        current = original
        model.onAction(NovelLibraryAction.RemoveFromLibrary)

        val removed = requireNotNull(model.uiState.value.undo)
        val update = library.onUpdateStatus
        library.onUpdateStatus = { _, _ -> throw IOException("offline") }
        model.onAction(NovelLibraryAction.FinishNotice(removed.id, true))

        val retry = requireNotNull(model.uiState.value.undo)

        assertTrue(retry.retrying)
        assertEquals(original.categoryIds, current?.categoryIds)
        library.onUpdateStatus = update
        model.onAction(NovelLibraryAction.FinishNotice(retry.id, true))
        assertEquals(original, current)
        assertEquals(1, writes.size)
    }

    @Test
    fun undoLeavesANewerMembershipOnAnotherDeviceAlone() = runTest {
        current = Item.copy(categoryIds = listOf(5L))
        model.onAction(NovelLibraryAction.RemoveFromLibrary)

        val removal = requireNotNull(model.uiState.value.undo)
        current = Item.copy(categoryIds = listOf(5L), membershipVersion = "newer")
        model.onAction(NovelLibraryAction.FinishNotice(removal.id, undo = true))

        assertEquals(listOf(5L), current?.categoryIds)
        assertNotNull(model.uiState.value.error)
    }

    @Test
    fun askingForShelvesAndDismissingWritesNothing() = runTest {
        failure = HttpException(Response.error<Any>(409, "".toResponseBody()))
        model.onAction(NovelLibraryAction.Add)
        assertTrue(model.uiState.value.picker)
        model.onAction(NovelLibraryAction.Dismiss)
        assertFalse(model.uiState.value.picker)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun managingARemovedFollowLeavesItOutsideTheLibrary() = runTest {
        model.onAction(NovelLibraryAction.Manage)
        assertFalse(model.uiState.value.picker)
        assertNotNull(model.uiState.value.error)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun applySendsOneVersionedSelectionIncludingDraftNames() = runTest {
        current = Item.copy(status = ReadingStatus.PAUSED)
        model.onAction(NovelLibraryAction.Manage)
        model.onAction(NovelLibraryAction.ApplyShelves(setOf(5L), listOf("Voyages")))
        assertEquals(FilingRequest("member", "shelves", ShelfPlacementRequest(listOf(5L), listOf("Voyages"))),
            writes.single())
        assertEquals("PAUSED", model.uiState.value.status)
    }

    @Test
    fun explicitStatusChoiceChangesAnExistingFollow() = runTest {
        current = Item
        model.onAction(NovelLibraryAction.SelectStatus("COMPLETED"))
        assertEquals("COMPLETED", model.uiState.value.status)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun aLostReplyReadsBackTheCommittedFollow() = runTest {
        loseReply = true
        model.onAction(NovelLibraryAction.Add)
        assertEquals(1, writes.size)
        assertEquals("PLAN_TO_READ", model.uiState.value.status)
        assertNull(model.uiState.value.notice)
        assertNull(model.uiState.value.error)
    }

    @Test
    fun networkFailureLeavesTheNovelOutsideTheLibrary() = runTest {
        failure = IOException("offline")
        model.onAction(NovelLibraryAction.Add)
        assertNull(model.uiState.value.status)
        assertNotNull(model.uiState.value.error)
    }

    @Test
    fun anUnconfirmedNewShelfKeepsThePickerOpenAfterALostReply() = runTest {
        current = Item
        model.onAction(NovelLibraryAction.Manage)
        loseReply = true
        model.onAction(NovelLibraryAction.ApplyShelves(emptySet(), listOf("Voyages")))

        assertTrue(model.uiState.value.picker)
        assertNotNull(model.uiState.value.error)
        assertNull(model.uiState.value.notice)
        assertFalse(model.uiState.value.busy)
    }

    @Test
    fun aMembershipConflictKeepsTheRefreshedChoicesAvailableForRetry() = runTest {
        current = Item
        model.onAction(NovelLibraryAction.Manage)
        current = Item.copy(categoryIds = listOf(5), membershipVersion = "changed")
        failure = HttpException(Response.error<Any>(409, "".toResponseBody()))
        model.onAction(NovelLibraryAction.ApplyShelves(emptySet()))

        assertEquals(setOf(5L), model.uiState.value.shelvedIds)
        assertTrue(model.uiState.value.picker)
        assertNotNull(model.uiState.value.error)
        assertFalse(model.uiState.value.busy)
    }
}
