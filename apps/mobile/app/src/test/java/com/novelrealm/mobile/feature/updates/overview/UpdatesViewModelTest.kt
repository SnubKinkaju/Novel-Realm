package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListChange
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.download.DownloadTestbed
import com.novelrealm.mobile.core.data.download.TEST_SOURCE_ID
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.updates.GetUpdates
import com.novelrealm.mobile.core.data.updates.UpdatesRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.updates.UpdatesPreferences
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.feature.updates.rows.UpdatesUiModel
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val COUNT = 3
private const val LAST_UPDATE = 1_765_000_000_000L

@OptIn(ExperimentalCoroutinesApi::class)
class UpdatesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** Three chapters of a novel of the library found a few minutes ago, a minute apart, the first the newest. */
    private class Library(val fixture: DatabaseFixture, val novel: Novel, val chapters: List<Chapter>,
        val downloads: DownloadTestbed) {
        val store = InMemoryPreferenceStore()
        val updates = UpdatesPreferences(store)
        val libraryPreferences = LibraryPreferences(store)
        val viewModel = UpdatesViewModel(GetUpdates(UpdatesRepository(fixture.handler), Dispatchers.Main), updates,
            libraryPreferences, ChapterDownloads(downloads.manager))

        val ids: List<Long> get() = chapters.map { it.id }
    }

    private suspend fun TestScope.library(): Library {
        val fixture = DatabaseFixture.open()
        val novel = fixture.novel(sourceId = TEST_SOURCE_ID)
        val novelId = novel.id
        val now = Clock.System.now()
        val chapters = (1..COUNT).map { index ->
            ChapterListRepository(fixture.handler).updateFromRemote(ChapterListChange(added = listOf(
                networkChapter(novelId, index, fetchedAt = now - index.minutes)))).single()
        }

        val library = Library(fixture, novel, chapters,
            DownloadTestbed.over(fixture, backgroundScope, mainDispatcherRule.dispatcher))

        library.libraryPreferences.lastUpdatedTimestamp.set(LAST_UPDATE)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { library.viewModel.uiState.collect {} }

        return library
    }

    private suspend fun UpdatesViewModel.shown(predicate: (List<Long>) -> Boolean) =
        uiState.first { !it.isLoading && predicate(it.items.map { item -> item.update.chapterId }) }

    @Test
    fun theUpdatesAreNewestFirstUnderTheirDayWithTheLastLibraryUpdate() = runTest {
        val library = library()
        val state = library.viewModel.shown { it.size == COUNT }

        assertEquals(library.ids, state.items.map { it.update.chapterId })
        assertTrue(state.uiModels.first() is UpdatesUiModel.Header)
        assertEquals(COUNT, state.uiModels.count { it is UpdatesUiModel.Item })
        assertEquals(LAST_UPDATE, state.lastUpdated)
        assertFalse(state.hasActiveFilters)
    }

    @Test
    fun theFiltersOfThePreferencesNarrowTheUpdates() = runTest {
        val library = library()

        library.viewModel.shown { it.size == COUNT }
        ChapterRepository(library.fixture.handler).setRead(listOf(library.ids[0]), read = true)
        library.updates.filterUnread.set(TriStateFilter.ENABLED_IS)

        val unread = library.viewModel.shown { it.size == COUNT - 1 }

        assertEquals(library.ids.drop(1), unread.items.map { it.update.chapterId })
        assertTrue(unread.hasActiveFilters)

        library.updates.filterUnread.set(TriStateFilter.ENABLED_NOT)

        assertEquals(listOf(library.ids[0]), library.viewModel.shown { it.size == 1 }.items.map { it.update.chapterId })
    }

    @Test
    fun aLongPressSelectsARangeThatAllInvertAndCancelChange() = runTest {
        val library = library()
        val viewModel = library.viewModel
        val (newest, _, oldest) = library.ids

        viewModel.shown { it.size == COUNT }
        viewModel.onAction(UpdatesAction.Select(newest, selected = true, fromLongPress = true))
        viewModel.onAction(UpdatesAction.Select(oldest, selected = true, fromLongPress = true))

        assertEquals(library.ids, viewModel.uiState.value.selected.map { it.update.chapterId })
        assertTrue(viewModel.uiState.value.selectionMode)

        viewModel.onAction(UpdatesAction.Select(newest, selected = false, fromLongPress = false))
        viewModel.onAction(UpdatesAction.InvertSelection)

        assertEquals(listOf(newest), viewModel.uiState.value.selected.map { it.update.chapterId })

        viewModel.onAction(UpdatesAction.SelectAll(true))
        assertEquals(COUNT, viewModel.uiState.value.selected.size)

        viewModel.onAction(UpdatesAction.SelectAll(false))
        assertFalse(viewModel.uiState.value.selectionMode)
    }

    @Test
    fun theFilterSheetOpensAndSeeingThePageResetsTheNewChapterCount() = runTest {
        val library = library()

        library.libraryPreferences.newUpdatesCount.set(4)
        library.viewModel.onAction(UpdatesAction.ShowFilter)
        assertTrue(library.viewModel.uiState.value.filterOpen)

        library.viewModel.onAction(UpdatesAction.DismissFilter)
        library.viewModel.onAction(UpdatesAction.Seen)

        assertFalse(library.viewModel.uiState.value.filterOpen)
        assertEquals(0, library.libraryPreferences.newUpdatesCount.get())
    }

    @Test
    fun theDownloadedFilterKeepsOrHidesTheDownloadedChapters() = runTest {
        val library = library()
        val newest = library.chapters.first()

        library.downloads.writeOnDisk(library.novel, newest)
        library.downloads.cache.invalidateCache()
        library.viewModel.uiState.first { state -> state.items.any { it.downloadState == Download.State.DOWNLOADED } }
        library.updates.filterDownloaded.set(TriStateFilter.ENABLED_IS)

        val downloaded = library.viewModel.shown { it.size == 1 }

        assertEquals(listOf(newest.id), downloaded.items.map { it.update.chapterId })
        assertTrue(downloaded.hasActiveFilters)

        library.updates.filterDownloaded.set(TriStateFilter.ENABLED_NOT)

        assertEquals(library.ids.drop(1),
            library.viewModel.shown { it.size == COUNT - 1 }.items.map { it.update.chapterId })
    }

    @Test
    fun eachUpdateShowsItsDownloadAndItsIndicatorQueuesOne() = runTest {
        val library = library()
        val (newest, middle, _) = library.chapters

        library.downloads.writeOnDisk(library.novel, newest)
        library.downloads.cache.invalidateCache()

        val downloaded = library.viewModel.uiState.first { state ->
            state.items.any { it.downloadState == Download.State.DOWNLOADED }
        }

        assertEquals(listOf(newest.id),
            downloaded.items.filter { it.downloadState != null }.map { it.update.chapterId })

        library.viewModel.onAction(UpdatesAction.Download(middle.id, ChapterDownloadTap.START))

        library.viewModel.uiState.first { state ->
            state.items.single { it.update.chapterId == middle.id }.downloadState != null
        }
    }
}
