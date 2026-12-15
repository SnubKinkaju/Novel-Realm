package com.novelrealm.mobile.feature.explore.shelving

import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.library.FIXTURE_INSTANT
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.libraryEntry
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseFixture
import com.novelrealm.mobile.core.data.sheetreport.SheetFixtureContext
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sheet.ReportedSheet
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val NOVEL = SNovel("/novels/$RECORDED_SLUG", "I Shall Seal the Heavens")

/** The library of a browse over the faked [server], the novels of the sites read through [sources]. */
internal fun browseLibraryViewModel(server: SheetFirstUseFixture, sources: SourceNovelRepository,
    clock: () -> Long = System::currentTimeMillis): BrowseLibraryViewModel {
    val library = server.library
    val shelves = BrowseShelfRepository(sources, server.firstUse, server.filing, server.libraryRepository,
        LibraryBrowseRepository(library, library, library, library::resume), clock)

    return BrowseLibraryViewModel(shelves, server.lookup)
}

class BrowseLibraryViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @get:Rule val folder = TemporaryFolder()

    private val novel = followedNovel(1)
    private val book = LibraryItemResponse(FIXTURE_INSTANT, listOf(3L, 7L), "version", novel, 0,
        ReadingStatus.READING, 1)
    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")
    private var now = 0L
    private lateinit var server: SheetFirstUseFixture
    private lateinit var page: SourcePage

    /** The view model of a browse of the site alpha, whose novel [NOVEL] the server knows as [novel] when [known]. */
    private suspend fun TestScope.model(known: Boolean = true): BrowseLibraryViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val extensions = ExtensionsFixture(listOf(TestSite("alpha", "Alpha")), folder.root, dispatcher)
        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)
        val sources = SourceNovelRepository(SourceBrowseRepository(registry, extensions.index, preferences,
            dispatcher), registry, dispatcher)
        val context = SheetFixtureContext(File(folder.root, "sheets"), backgroundScope, dispatcher)

        server = SheetFirstUseFixture(context) { registry.siteOf(it)?.key }
        extensions.index.load()
        preferences.setExtensionAdded("alpha", added = true)
        runCurrent()
        page = SourcePage(registry.sources.value.keys.single(), NOVEL.url)

        if (known) server.lookup.remember(page, ReportedSheet(novel.id, 30))

        return browseLibraryViewModel(server, sources) { now }
    }

    private fun BrowseLibraryViewModel.hold() = onAction(BrowseLibraryAction.Hold(page, NOVEL))

    /** The adds to the library wait for [release] before the server takes them. */
    private fun holdAdds(release: CompletableDeferred<Unit>) {
        val add = server.entries.onAdd

        server.entries.onAdd = { request -> release.await().let { add(request) } }
    }

    @Test
    fun namedDefaultAddsImmediatelyAndIgnoresDuplicateHoldsDuringTheWrite() = runTest {
        val model = model()
        val shelf = server.library.shelves.last().id

        server.library.destination = ShelfPreferenceResponse(shelf, ShelfDestinationType.CATEGORY)
        model.onAction(BrowseLibraryAction.Refresh)

        val release = CompletableDeferred<Unit>()

        holdAdds(release)
        model.hold()
        model.hold()

        assertEquals(setOf(novel.id), model.uiState.value.ids)

        release.complete(Unit)
        runCurrent()

        assertEquals(listOf(AddLibraryEntryRequest(novel.id, 30, null)), server.added)
        assertEquals(listOf(shelf), server.filed.single().placement?.categoryIds)
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun askingWithSeveralShelvesWaitsForTheChoiceAndBackCancelsTheAddition() = runTest {
        val model = model()

        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertEquals(page, model.uiState.value.picker?.page)

        model.onAction(BrowseLibraryAction.Dismiss)

        assertTrue(server.added.isEmpty())
        assertTrue(model.uiState.value.ids.isEmpty())

        model.hold()
        model.onAction(BrowseLibraryAction.Choose(server.library.shelves.map { it.id }))

        assertEquals(server.library.shelves.map { it.id }, server.filed.single().placement?.categoryIds)
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun aReturnWithinAMinuteKeepsTheShelvesItReadFirst() = runTest {
        val model = model()

        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.UNCATEGORIZED)
        now += 59_999
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertEquals(page, model.uiState.value.picker?.page)

        model.onAction(BrowseLibraryAction.Dismiss)
        now += 1
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertNull(model.uiState.value.picker)
        assertEquals(1, server.added.size)
        assertTrue(server.filed.isEmpty())
    }

    @Test
    fun aShelfCreatedInTheLibraryShowsInThePickerWithinTheMinute() = runTest {
        val model = model()

        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        model.onAction(BrowseLibraryAction.Refresh)
        server.filing.create("Nouvelle", server.library.summary.shelfVersion)
        now += 1_000
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertEquals("Nouvelle", model.uiState.value.picker?.choices?.shelves?.last()?.name)
    }

    @Test
    fun confirmingAnEmptySelectionDisablesThePickerUntilTheWriteFinishes() = runTest {
        val model = model()
        val release = CompletableDeferred<Unit>()

        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        holdAdds(release)
        model.hold()
        model.onAction(BrowseLibraryAction.Choose(emptyList()))
        model.onAction(BrowseLibraryAction.Dismiss)
        model.onAction(BrowseLibraryAction.Choose(listOf(3L)))

        assertTrue(model.uiState.value.picker?.saving == true)

        release.complete(Unit)
        runCurrent()

        assertEquals(1, server.added.size)
        assertTrue(server.filed.isEmpty())
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun anInterveningMembershipPreventsUndoAndReloadsTheBadge() = runTest {
        val model = model()

        server.entries.onList = { listOf(libraryEntry(novel)) }
        server.entry = book
        model.hold()

        assertFalse(novel.id in model.uiState.value.ids)

        model.hold()

        assertTrue(novel.id in model.uiState.value.ids)
        assertTrue(server.filed.isEmpty())
        assertEquals(UiText.Resource(R.string.ui_shelf_placement_changed_message),
            model.uiState.value.notices.single().message)
    }

    @Test
    fun explicitUncategorizedPreferenceBypassesTheDialogEvenWithSeveralShelves() = runTest {
        val model = model()

        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertEquals(1, server.added.size)
        assertTrue(server.filed.isEmpty())
        assertNull(model.uiState.value.picker)
    }

    @Test
    fun anEmptyShelfListAddsWithoutACategory() = runTest {
        val model = model()

        server.library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK)
        server.library.summary = server.library.summary.copy(categories = emptyList())
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertEquals(1, server.added.size)
        assertTrue(server.filed.isEmpty())
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun removalUsesTheCurrentMembershipVersionImmediately() = runTest {
        val model = model()

        server.entries.onList = { listOf(libraryEntry(novel)) }
        server.entry = book
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertFalse(novel.id in model.uiState.value.ids)
        assertEquals(listOf(SelectedEntryRequest("version", novel.id)), server.library.removed?.propertyEntries)
        assertTrue(model.uiState.value.notices.isEmpty())
    }

    @Test
    fun failedRemovalRestoresTheBadge() = runTest {
        val model = model()

        server.entries.onList = { listOf(libraryEntry(novel)) }
        server.entry = book
        server.library.refuseRemoval = true
        model.onAction(BrowseLibraryAction.Refresh)
        model.hold()

        assertTrue(novel.id in model.uiState.value.ids)
        assertNull(model.uiState.value.notices.single().actionLabel)
    }

    @Test
    fun failedRefreshKeepsTheLastKnownMembership() = runTest {
        val model = model()

        server.entries.onList = { listOf(libraryEntry(novel)) }
        model.onAction(BrowseLibraryAction.Refresh)

        assertEquals(setOf(novel.id), model.uiState.value.ids)

        server.entries.onList = { throw IOException("timeout") }
        model.onAction(BrowseLibraryAction.Refresh)

        assertEquals(setOf(novel.id), model.uiState.value.ids)
    }

    @Test
    fun aNovelTheServerDoesNotKnowIsReadOnItsSiteReportedThenAdded() = runTest {
        val model = model(known = false)

        model.hold()

        val state = model.uiState.first { it.busy.isEmpty() && it.ids.isNotEmpty() }

        assertEquals(listOf("alpha"), server.sheets.reports.map { it.source })
        assertEquals(listOf(AddLibraryEntryRequest(12, 30, null)), server.added)
        assertEquals(setOf(12L), state.ids)
        assertEquals(12L, state.known[page]?.novelId)
    }

    @Test
    fun aReportThatCannotReachTheServerSaysTheNovelWillBeSent() = runTest {
        val model = model(known = false)

        server.sheets.onReport = { throw IOException("offline") }
        model.hold()

        val state = model.uiState.first { it.busy.isEmpty() && it.notices.isNotEmpty() }

        assertEquals(UiText.Resource(R.string.common_report_waiting_message), state.notices.single().message)
        assertTrue(state.ids.isEmpty())
        assertTrue(server.added.isEmpty())
    }
}
