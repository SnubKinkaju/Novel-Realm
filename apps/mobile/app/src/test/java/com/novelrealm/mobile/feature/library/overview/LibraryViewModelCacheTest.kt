package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.library.FakeCategoryApi
import com.novelrealm.mobile.core.data.library.FakeLibraryEntryApi
import com.novelrealm.mobile.core.data.library.LibraryScreenApiStub
import com.novelrealm.mobile.core.data.library.display.LibraryDisplayStore
import com.novelrealm.mobile.core.data.library.display.LibrarySnapshotStore
import com.novelrealm.mobile.core.data.library.entry.LibraryBrowseRepository
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.core.data.library.entry.LibraryRepository
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.data.library.shelf.ShelfFilingRepository
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.feature.library.browse.libraryFeedback
import com.novelrealm.mobile.feature.library.cache.keptItems
import com.novelrealm.mobile.feature.library.tabs.tabKey
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibraryViewModelCacheTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val api = LibraryScreenApiStub()
    private val display = LibraryDisplayStore(InMemorySharedPreferences())
    @get:Rule val folder = TemporaryFolder()
    private val alpha = LibraryCriteria(scope = ShelfScopeType.CATEGORY, categoryId = 3)

    private fun model(reader: Long = 5) = LibraryViewModel(
        LibraryBrowseRepository(api, api, api, api::resume),
        ShelfFilingRepository(api, api, api, FakeCategoryApi()),
        display,
        LibrarySnapshotStore({ folder.root }, { reader }, mainDispatcherRule.dispatcher),
        LibraryRepository(FakeLibraryEntryApi()),
        ProgressRepository(FakeChapterProgressApi()),
    )

    private fun shelf(vararg ids: Long) = listOf(ids.map {
        LibraryItemResponse("date", emptyList(), "member", followedNovel(it), 0, ReadingStatus.READING, 3)
    })

    private fun ids(state: LibraryUiState) = state.items.map { it.novel.id }

    @Test
    fun aReturnWithinAMinuteKeepsThePageWhileTheShelvesAreUnchangedUntilANewNotification() = runTest {
        api.pages = shelf(1)

        val model = model()
        model.onAction(LibraryAction.Start(unreadNotifications = 0))
        api.pages = shelf(2)
        model.onAction(LibraryAction.Start(unreadNotifications = 0))

        val kept = ids(model.uiState.value)
        model.onAction(LibraryAction.Start(unreadNotifications = 1))

        assertEquals(listOf(1L), kept)
        assertEquals(listOf(2L), ids(model.uiState.value))
    }

    @Test
    fun aReturnWithinAMinuteReloadsWhenANovelWasAddedOrReadFromAnotherScreen() = runTest {
        api.pages = shelf(1)

        val model = model()
        model.onAction(LibraryAction.Start(unreadNotifications = 0))
        api.pages = shelf(1, 2)
        api.summary = api.summary.copy(allCount = 3, unreadChapters = 9)
        model.onAction(LibraryAction.Start(unreadNotifications = 0))

        assertEquals(listOf(1L, 2L), ids(model.uiState.value))
        assertEquals(9L, model.uiState.value.summary?.unreadChapters)
    }

    @Test
    fun aColdStartDrawsTheLastPageOfItsReaderBeforeTheServerAnswers() = runTest {
        api.pages = shelf(1, 2)
        model().onAction(LibraryAction.Start(unreadNotifications = 0))
        api.fail = true

        val reopened = model()
        val cold = reopened.uiState.value
        reopened.onAction(LibraryAction.Start(unreadNotifications = 0))

        assertEquals(listOf(1L, 2L), ids(cold))
        assertEquals(NrPhase.Content, libraryFeedback(cold) {}.phase)
        assertEquals(listOf(1L, 2L), ids(reopened.uiState.value))
        assertEquals(NrPhase.Loading(), libraryFeedback(model(reader = 6).uiState.value) {}.phase)
    }

    @Test
    fun aColdStartOfflineDrawsEveryTabSeenOnline() = runTest {
        api.pages = shelf(1)
        model().onAction(LibraryAction.Refresh)
        api.fail = true

        val reopened = model()
        reopened.onAction(LibraryAction.Start(unreadNotifications = 0))
        reopened.onAction(LibraryAction.Browse(alpha))

        assertEquals(listOf(1L), ids(reopened.uiState.value))
        assertEquals(true, reopened.uiState.value.offline)
    }

    @Test
    fun aColdStartAsksAgainForTheNeighbourTabsItReadBackFromTheDevice() = runTest {
        api.pages = shelf(1)
        model().onAction(LibraryAction.Refresh)
        api.pages = shelf(2)

        val reopened = model()
        val stored = reopened.uiState.value.keptItems(alpha.tabKey)
        reopened.onAction(LibraryAction.Start(unreadNotifications = 0))

        assertEquals(listOf(1L), stored?.map { it.novel.id })
        assertEquals(listOf(2L), reopened.uiState.value.keptItems(alpha.tabKey)?.map { it.novel.id })
    }

    @Test
    fun theNeighbourTabIsReadyBeforeTheSwipeAndKeepsItsNovelsOffline() = runTest {
        api.pages = shelf(1)

        val model = model()
        model.onAction(LibraryAction.Refresh)

        val neighbour = model.uiState.value.keptItems(alpha.tabKey)
        api.fail = true
        model.onAction(LibraryAction.Browse(alpha))

        assertEquals(listOf(1L), neighbour?.map { it.novel.id })
        assertEquals(listOf(1L), ids(model.uiState.value))
        assertEquals(true, model.uiState.value.offline)
    }
}
