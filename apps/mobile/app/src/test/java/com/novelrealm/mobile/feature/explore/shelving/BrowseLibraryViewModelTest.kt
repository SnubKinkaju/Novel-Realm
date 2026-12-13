package com.novelrealm.mobile.feature.explore.shelving

import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.FIXTURE_INSTANT
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BrowseLibraryViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val novel = followedNovel(1)
    private val api = LibraryScreenApiStub()
    private val entries = FakeLibraryEntryApi()
    private val book = LibraryItemResponse(FIXTURE_INSTANT, listOf(3L, 7L), "version", novel, 0,
        ReadingStatus.READING, 1)
    private var waitForWrite: CompletableDeferred<Unit>? = null
    private val writes = mutableListOf<FilingRequest>()
    private val filing = object : LibraryFilingApi by api {
        override suspend fun get(novelId: Long) = book

        override suspend fun add(novelId: Long, filingRequest: FilingRequest): LibraryItemResponse {
            writes += filingRequest
            waitForWrite?.await()

            return book
        }
    }

    private var now = 0L
    private val shelfFiling = ShelfFilingRepository(filing, api, api, FakeCategoryApi())
    private val model = BrowseLibraryViewModel(BrowseShelfRepository(shelfFiling, LibraryRepository(entries),
        LibraryBrowseRepository(api, api, api, api::resume)) { now })

    @Test
    fun namedDefaultAddsImmediatelyAndIgnoresDuplicateHoldsDuringTheWrite() = runTest {
        val shelf = api.shelves.last().id
        api.destination = ShelfPreferenceResponse(shelf, ShelfDestinationType.CATEGORY)
        model.onAction(BrowseLibraryAction.Refresh)

        val release = CompletableDeferred<Unit>()
        waitForWrite = release
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        model.onAction(BrowseLibraryAction.Toggle(novel.id))

        assertEquals(setOf(novel.id), model.uiState.value.ids)
        assertEquals(listOf(shelf), writes.single().placement?.categoryIds)
        release.complete(Unit)
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun askingWithSeveralShelvesWaitsForTheChoiceAndBackCancelsTheAddition() = runTest {
        api.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertEquals(novel.id, model.uiState.value.picker?.book)
        model.onAction(BrowseLibraryAction.Dismiss)
        assertTrue(writes.isEmpty())
        assertTrue(model.uiState.value.ids.isEmpty())

        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        model.onAction(BrowseLibraryAction.Choose(api.shelves.map { it.id }))
        assertEquals(api.shelves.map { it.id }, writes.single().placement?.categoryIds)
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun aReturnWithinAMinuteKeepsTheShelvesItReadFirst() = runTest {
        api.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        api.destination = ShelfPreferenceResponse(null, ShelfDestinationType.UNCATEGORIZED)

        now += 59_999
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertEquals(novel.id, model.uiState.value.picker?.book)

        model.onAction(BrowseLibraryAction.Dismiss)
        now += 1
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertNull(model.uiState.value.picker)
        assertEquals(emptyList<Long>(), writes.single().placement?.categoryIds)
    }

    @Test
    fun aShelfCreatedInTheLibraryShowsInThePickerWithinTheMinute() = runTest {
        api.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        shelfFiling.create("Nouvelle", api.summary.shelfVersion)

        now += 1_000
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))

        assertEquals("Nouvelle", model.uiState.value.picker?.choices?.shelves?.last()?.name)
    }

    @Test
    fun confirmingAnEmptySelectionDisablesThePickerUntilTheWriteFinishes() = runTest {
        api.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)

        val release = CompletableDeferred<Unit>()
        waitForWrite = release
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        model.onAction(BrowseLibraryAction.Choose(emptyList()))
        model.onAction(BrowseLibraryAction.Dismiss)
        model.onAction(BrowseLibraryAction.Choose(listOf(3L)))

        assertTrue(model.uiState.value.picker?.saving == true)
        assertEquals(emptyList<Long>(), writes.single().placement?.categoryIds)
        release.complete(Unit)
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun anInterveningMembershipPreventsUndoAndReloadsTheBadge() = runTest {
        entries.onList = { listOf(libraryEntry(novel)) }
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertFalse(novel.id in model.uiState.value.ids)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))

        assertTrue(novel.id in model.uiState.value.ids)
        assertTrue(writes.isEmpty())
        assertEquals(UiText.Resource(R.string.ui_shelf_placement_changed_message),
            model.uiState.value.notices.single().message)
    }

    @Test
    fun explicitUncategorizedPreferenceBypassesTheDialogEvenWithSeveralShelves() = runTest {
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertEquals(emptyList<Long>(), writes.single().placement?.categoryIds)
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun anEmptyShelfListAddsWithoutACategory() = runTest {
        api.summary = api.summary.copy(categories = emptyList())
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertTrue(writes.single().placement?.categoryIds.orEmpty().isEmpty())
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun removalUsesTheCurrentMembershipVersionImmediately() = runTest {
        entries.onList = { listOf(libraryEntry(novel)) }
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertFalse(novel.id in model.uiState.value.ids)
        assertEquals(listOf(SelectedEntryRequest("version", novel.id)), api.removed?.propertyEntries)
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun failedRemovalRestoresTheBadge() = runTest {
        entries.onList = { listOf(libraryEntry(novel)) }
        api.refuseRemoval = true
        model.onAction(BrowseLibraryAction.Refresh)
        model.onAction(BrowseLibraryAction.Toggle(novel.id))
        assertTrue(novel.id in model.uiState.value.ids)
        assertNull(model.uiState.value.notices.single().actionLabel)
    }

    @Test
    fun failedRefreshKeepsTheLastKnownMembership() = runTest {
        entries.onList = { listOf(libraryEntry(novel)) }
        model.onAction(BrowseLibraryAction.Refresh)
        assertEquals(setOf(novel.id), model.uiState.value.ids)

        entries.onList = { throw java.io.IOException("timeout") }
        model.onAction(BrowseLibraryAction.Refresh)
        assertEquals(setOf(novel.id), model.uiState.value.ids)
    }
}
