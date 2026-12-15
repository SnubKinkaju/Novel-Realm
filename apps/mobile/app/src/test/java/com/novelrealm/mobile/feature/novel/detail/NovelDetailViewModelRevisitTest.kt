package com.novelrealm.mobile.feature.novel.detail

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FakeNovelReadingApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterFavorite
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")
private val Chapter1 = chapterResponse(id = 10L, novelId = NOVEL_ID, chapterNumber = 1)
private val Chapter2 = chapterResponse(id = 20L, novelId = NOVEL_ID, chapterNumber = 2)

/** The page of a novel opened a second time in the session, as Mihon draws a title from its database. */
class NovelDetailViewModelRevisitTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** The server answers the novel, its chapters and the marks of the member once this completes. */
    private var server = CompletableDeferred(Unit)
    private var marksFail = false
    private var marksAsked = 0

    private val novels = NovelRepository(FakeNovelApi().apply { onFindById = { server.await(); Novel } })

    private val chapters = ChapterRepository(FakeChapterApi().apply {
        onFindAllByNovel = { server.await(); listOf(Chapter2, Chapter1) }
        onFindById = { id -> chapterDetailResponse(listOf(Chapter1, Chapter2).first { it.id == id }) }
    })

    private val activity = ChapterActivityRepository(
        ProgressRepository(FakeChapterProgressApi().apply {
            onNovelProgress = {
                marksAsked += 1

                if (marksFail) throw IOException("offline")

                server.await()
                listOf(chapterProgress(chapterId = Chapter1.id, read = true))
            }
        }),
        FavoriteRepository(FakeChapterFavoriteApi().apply {
            onListForNovel = { novelId ->
                server.await()
                listOf(chapterFavorite(chapterId = Chapter2.id, novelId = novelId))
            }
        }),
    )

    private val reading = NovelReadingRepository(FakeNovelReadingApi().apply {
        onResume = { NovelResumeResponse(null, ResumeMode.RESUME, 1, ResumeChapter(Chapter2.id, 2, 0), 2) }
    })

    @Test
    fun aPageOpenedAgainShowsWhatItLastShowedBeforeTheServerAnswers() {
        visitAndLeave()
        server = CompletableDeferred()

        val again = open().second.uiState.value

        assertFalse(again.isLoading)
        assertTrue(again.isRefreshing)
        assertEquals(Novel, again.novel)
        assertEquals(listOf(Chapter1, Chapter2), again.chapters)
        assertTrue(again.isRead(Chapter1.id))
        assertEquals(setOf(Chapter2.id), again.favoriteChapterIds)
        assertEquals(Chapter2, again.resumeChapter)
    }

    @Test
    fun theRefreshOfAPageOpenedAgainEndsOnceTheServerAnswers() {
        visitAndLeave()
        server = CompletableDeferred()

        val viewModel = open().second
        server.complete(Unit)

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertNull(viewModel.uiState.value.listError)
    }

    /** The screen leaves its first start out, whose progress the refresh of the page asks for already. */
    @Test
    fun aPageOpenedAgainAsksForTheMarksOnce() {
        visitAndLeave()
        server = CompletableDeferred()
        marksAsked = 0

        open()
        server.complete(Unit)

        assertEquals(1, marksAsked)
    }

    /** The marks of the refresh were asked before the chapter was read in the reader, which recorded it meanwhile. */
    @Test
    fun aReturnFromTheReaderDuringTheRefreshShowsWhatTheReaderRecordedWithoutAskingAgain() {
        visitAndLeave()
        server = CompletableDeferred()
        marksAsked = 0

        val viewModel = open().second
        activity.kept.record(NOVEL_ID, ChapterProgress(Chapter2.id, read = true))
        viewModel.onAction(NovelDetailAction.RefreshProgress)
        server.complete(Unit)

        assertEquals(1, marksAsked)
        assertTrue(viewModel.uiState.value.isRead(Chapter2.id))
        assertTrue(viewModel.uiState.value.isRead(Chapter1.id))
    }

    @Test
    fun aPageLeftBeforeTheMarksOfTheMemberArrivedWaitsForTheServerAgain() {
        marksFail = true
        visitAndLeave()
        server = CompletableDeferred()

        val again = open().second.uiState.value

        assertTrue(again.isLoading)
        assertNull(again.novel)
    }

    @Test
    fun theMarksOfAMemberWhoSignedOutAreNeverDrawnForTheNext() {
        visitAndLeave()
        activity.forget()
        server = CompletableDeferred()

        val again = open().second.uiState.value

        assertTrue(again.isLoading)
        assertTrue(again.progress.isEmpty())
    }

    /** The navigation of a session outlives its end, so its pages can be cleared once the next member signed in. */
    @Test
    fun aPageOfAMemberWhoSignedOutClearedAfterTheNextSignedInIsNeverDrawnForTheNext() {
        val (store, viewModel) = open()
        assertFalse(viewModel.uiState.value.isRefreshing)
        activity.forget()
        store.clear()
        server = CompletableDeferred()

        val again = open().second.uiState.value

        assertTrue(again.isLoading)
        assertTrue(again.progress.isEmpty())
    }

    private fun visitAndLeave() {
        val (store, viewModel) = open()

        assertFalse(viewModel.uiState.value.isRefreshing)
        store.clear()
    }

    private fun open(): Pair<ViewModelStore, NovelDetailViewModel> {
        val store = ViewModelStore()
        val factory = viewModelFactory {
            initializer {
                NovelDetailViewModel(NOVEL_ID, reading, novels, chapters,
                    ChapterGestureStore(InMemorySharedPreferences()), activity)
            }
        }

        return store to ViewModelProvider(store, factory)[NovelDetailViewModel::class.java]
    }
}
