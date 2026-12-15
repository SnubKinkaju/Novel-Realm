package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.sheet.NovelSite
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.client.model.ChapterDirection
import com.novelrealm.mobile.feature.novel.filter.InheritedView
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import app.cash.turbine.test
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterFavorite
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")
private val Chapter1 = chapterResponse(id = 10L, novelId = NOVEL_ID, chapterNumber = 1)
private val Chapter2 = chapterResponse(id = 20L, novelId = NOVEL_ID, chapterNumber = 2)
private val Chapter3 = chapterResponse(id = 30L, novelId = NOVEL_ID, chapterNumber = 3)

class NovelDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val backend = NovelBackendFake()

    @Test
    fun loadShowsTheNovelWithItsChaptersInReadingOrderOnceEverySourceAnswered() = runTest {
        val novelAnswer = CompletableDeferred<NovelDetailResponse>()
        backend.novelAnswer = novelAnswer

        val viewModel = backend.viewModel()

        viewModel.uiState.test {
            val loading = awaitItem()
            assertTrue(loading.isLoading)
            assertNull(loading.novel)

            novelAnswer.complete(Novel)

            val loaded = expectMostRecentItem()
            assertFalse(loaded.isLoading)
            assertFalse(loaded.isRefreshing)
            assertEquals(Novel, loaded.novel)
            assertEquals(listOf(Chapter1, Chapter2, Chapter3), loaded.chapters)
            assertEquals(Chapter2, loaded.resumeChapter)
            assertTrue(loaded.isRead(Chapter1.id))
            assertEquals(setOf(Chapter3.id), loaded.favoriteChapterIds)
        }
    }

    @Test
    fun theChapterTheResumeBarOpensIsReadFromNoSourceBeforeTheMemberOpensIt() = runTest {
        val chapterAnswer = CompletableDeferred<List<ChapterResponse>>()
        backend.chapterAnswer = chapterAnswer

        val viewModel = backend.viewModel()
        chapterAnswer.complete(listOf(Chapter3, Chapter1, Chapter2))

        assertEquals(Chapter2, viewModel.uiState.value.resumeChapter)
        assertEquals(emptyList<Long>(), backend.fetchedChapters)
    }

    @Test
    fun aNovelTheServerListsNoChapterOfReadsItsSitesOnceAsMihonDoes() = runTest {
        backend.chapterAnswer = CompletableDeferred(emptyList())
        backend.onSiteSync = {
            backend.chapterAnswer = CompletableDeferred(listOf(Chapter1))
            true
        }

        val viewModel = backend.viewModel()

        assertEquals(1, backend.siteSyncs)
        assertEquals(listOf(Chapter1), viewModel.uiState.value.orderedChapters)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun aSiteThatListsNoChapterEitherIsReadOnlyOnce() = runTest {
        backend.chapterAnswer = CompletableDeferred(emptyList())

        val viewModel = backend.viewModel()

        assertEquals(1, backend.siteSyncs)
        assertEquals(emptyList<ChapterResponse>(), viewModel.uiState.value.orderedChapters)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun theNovelShowsAsSoonAsItArrivesWhileItsChaptersLoadUnderTheRefreshIndicator() = runTest {
        val chapterAnswer = CompletableDeferred<List<ChapterResponse>>()
        backend.chapterAnswer = chapterAnswer

        val viewModel = backend.viewModel()

        val shown = viewModel.uiState.value
        assertEquals(Novel, shown.novel)
        assertFalse(shown.isLoading)
        assertTrue(shown.awaitingChapters)

        chapterAnswer.complete(listOf(Chapter3, Chapter1, Chapter2))

        val loaded = viewModel.uiState.value
        assertEquals(listOf(Chapter1, Chapter2, Chapter3), loaded.orderedChapters)
        assertFalse(loaded.isRefreshing)
        assertFalse(loaded.awaitingChapters)
    }

    @Test
    fun thePageNamesTheSiteOfTheNovelWithTheSourceItsGenresAreSearchedIn() = runTest {
        val site = NovelSite(sourceId = 7L, name = "Alpha", installed = true, webUrl = "https://alpha.example.org/a")

        backend.site = site

        val viewModel = backend.viewModel()

        assertEquals(site, viewModel.uiState.value.site)
    }

    @Test
    fun aFailedNovelShowsItsErrorAndRetryLoadsAgain() = runTest {
        backend.novelFailure = IOException("offline")

        val viewModel = backend.viewModel()

        assertEquals(UiText.Resource(R.string.error_network_unreachable_message), viewModel.uiState.value.error)

        backend.novelFailure = null
        viewModel.onAction(NovelDetailAction.Retry)

        assertNull(viewModel.uiState.value.error)
        assertEquals(Novel, viewModel.uiState.value.novel)
    }

    @Test
    fun theShowingDuringTheLoadRefreshesNothingAndALaterOneAsksOnlyWhereToResume() = runTest {
        val novelAnswer = CompletableDeferred<NovelDetailResponse>()
        backend.novelAnswer = novelAnswer

        val viewModel = backend.viewModel()
        val callsOfTheLoad = backend.progressCalls
        val bookmarksOfTheLoad = backend.bookmarkCalls

        viewModel.onAction(NovelDetailAction.RefreshProgress)
        assertEquals(callsOfTheLoad, backend.progressCalls)
        assertEquals(bookmarksOfTheLoad, backend.bookmarkCalls)

        novelAnswer.complete(Novel)

        val resumesOfTheLoad = backend.resumeCalls

        viewModel.onAction(NovelDetailAction.RefreshProgress)
        assertEquals(callsOfTheLoad, backend.progressCalls)
        assertEquals(bookmarksOfTheLoad, backend.bookmarkCalls)
        assertEquals(resumesOfTheLoad + 1, backend.resumeCalls)
        assertEquals(1, backend.novelCalls)
    }

    @Test
    fun unknownGestureFallsBackAndChangingItSurvivesRecreation() = runTest {
        backend.gestures.edit().putString("mode", "retired").apply()

        val model = backend.viewModel()
        assertEquals(ChapterSwipeMode.STANDARD, model.uiState.value.swipes)

        model.onAction(NovelDetailAction.SetSwipes(ChapterSwipeMode.REVERSED))

        assertEquals(ChapterSwipeMode.REVERSED, model.uiState.value.swipes)
        assertEquals("REVERSED", backend.gestures.getString("mode", null))
        assertEquals(ChapterSwipeMode.REVERSED, backend.viewModel().uiState.value.swipes)
    }

    @Test
    fun aRangeIsSelectedInReadingOrderWhateverTheSortShown() = runTest {
        val viewModel = backend.viewModel()

        val descending = InheritedView.copy(sortDirection = ChapterDirection.DESC)
        viewModel.onAction(NovelDetailAction.ApplyView(false, descending, keepOpen = true))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(Chapter3.id)))
        viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.ExtendTo(Chapter1.id)))

        val uiState = viewModel.uiState.value
        assertEquals(listOf(Chapter3, Chapter2, Chapter1), uiState.orderedChapters)
        assertEquals(setOf(Chapter1.id, Chapter2.id, Chapter3.id), uiState.selection.selectedIds)
    }
}

/** The server of the page: the calls the page makes answer. */
private class NovelBackendFake {

    var novelAnswer = CompletableDeferred(Novel)
    var novelFailure: Exception? = null
    var site: NovelSite? = null

    var progressCalls = 0
        private set

    var novelCalls = 0
        private set

    var chapterAnswer = CompletableDeferred(listOf(Chapter3, Chapter1, Chapter2))

    private val novelApi = FakeNovelApi().apply {
        onFindById = {
            novelCalls += 1
            novelFailure?.let { failure -> throw failure } ?: novelAnswer.await()
        }
    }

    val fetchedChapters = mutableListOf<Long>()

    private val chapterApi = FakeChapterApi().apply {
        onFindAllByNovel = { chapterAnswer.await() }
        onFindById = { id ->
            fetchedChapters += id
            chapterDetailResponse(listOf(Chapter1, Chapter2, Chapter3).first { it.id == id })
        }
    }

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = {
            progressCalls += 1
            listOf(chapterProgress(chapterId = Chapter1.id, read = true))
        }
    }

    var bookmarkCalls = 0
        private set

    var resumeCalls = 0
        private set

    private val favoriteApi = FakeChapterFavoriteApi().apply {
        onListForNovel = { novelId ->
            bookmarkCalls += 1
            listOf(chapterFavorite(chapterId = Chapter3.id, novelId = novelId))
        }
    }

    val gestures = InMemorySharedPreferences()

    /** The reports of the chapters of the sites, which [onSiteSync] answers: true when the server took some. */
    var siteSyncs = 0
        private set

    var onSiteSync: () -> Boolean = { false }

    fun viewModel() = NovelDetailViewModel(
        novelId = NOVEL_ID,
        novelRepository = NovelRepository(novelApi) { site },
        readingRepository = NovelReadingRepository(FakeNovelReadingApi().apply {
            onResume = {
                resumeCalls += 1
                NovelResumeResponse(null, ResumeMode.RESUME, 1, ResumeChapter(Chapter2.id, 2, 0), 3)
            }
        }),
        chapterRepository = ChapterRepository(chapterApi, siteSync = { _, _ ->
            siteSyncs += 1
            onSiteSync()
        }),
        gestureStore = ChapterGestureStore(gestures),
        activityRepository = ChapterActivityRepository(
            progressRepository = ProgressRepository(progressApi),
            favoriteRepository = FavoriteRepository(favoriteApi),
        ),
    )
}
