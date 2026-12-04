package com.novelrealm.mobile.ui.reader.chapter.session

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.catalog.FakeChapterApi
import com.novelrealm.mobile.data.remote.api.library.FakeFavoriteApi
import com.novelrealm.mobile.data.remote.api.library.FakeProgressApi
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterFavoriteDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.repository.catalog.ChapterRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 3L
private const val UNKNOWN_CHAPTER_ID = 99L
private const val SAVED_PERCENT = 40
private const val END_PERCENT = 98
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val First = ChapterDto(id = 11L, novelId = NOVEL_ID, chapterNumber = 1)
private val Second = ChapterDto(id = 12L, novelId = NOVEL_ID, chapterNumber = 2)
private val Third = ChapterDto(id = 13L, novelId = NOVEL_ID, chapterNumber = 3)

class ReaderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val chapters = listOf(Third, First, Second)
    private var listFails = false

    private val chapterApi = FakeChapterApi().apply {
        onGetChaptersByNovel = {
            if (listFails) throw IOException("offline")
            chapters
        }

        onGetChapter = { id ->
            val chapter = chapters.firstOrNull { it.id == id } ?: throw IOException("offline")
            ChapterDetailDto(
                id = chapter.id,
                novelId = chapter.novelId,
                chapterNumber = chapter.chapterNumber,
                content = "Chapitre ${chapter.chapterNumber}",
            )
        }
    }

    private var progress = emptyList<ChapterProgressDto>()
    private val markedRead = mutableListOf<Long>()
    private val savedPositions = mutableListOf<Pair<Long, Int>>()

    private val progressApi = FakeProgressApi().apply {
        onGetNovelProgress = { progress }
        onMarkRead = { chapterId, body ->
            markedRead += chapterId
            ChapterProgressDto(chapterId = chapterId, read = body.read)
        }

        onSavePosition = { chapterId, body ->
            savedPositions += chapterId to body.percent
            ChapterProgressDto(chapterId = chapterId, scrollPosition = body.percent)
        }
    }

    private var favorites = emptyList<Long>()
    private val added = mutableListOf<Long>()
    private val removed = mutableListOf<Long>()

    private val favoriteApi = FakeFavoriteApi().apply {
        onGetForNovel = { favorites.map { chapterId -> ChapterFavoriteDto(chapterId = chapterId, novelId = NOVEL_ID) } }
        onAdd = { chapterId ->
            added += chapterId
            ChapterFavoriteDto(chapterId = chapterId, novelId = NOVEL_ID)
        }

        onRemove = { chapterId -> removed += chapterId }
    }

    @Test
    fun openingShowsTheChapterWithItsNeighboursBookmarkAndResumePosition() = runTest {
        progress = listOf(ChapterProgressDto(chapterId = Second.id, scrollPosition = SAVED_PERCENT))
        favorites = listOf(Second.id)

        val state = readerViewModel(Second.id).state.value

        assertFalse(state.isLoading)
        assertEquals(Second.id, state.chapter?.id)
        assertEquals(listOf(First, Second, Third), state.chapters)
        assertEquals(First, state.previousChapter)
        assertEquals(Third, state.nextChapter)
        assertEquals(2, state.position)
        assertEquals(SAVED_PERCENT, state.initialPercent)
        assertTrue(state.isFavorite)
        assertFalse(state.isRead)
    }

    @Test
    fun aChapterAlreadyReadReopensAtItsTop() = runTest {
        progress = listOf(
            ChapterProgressDto(chapterId = Second.id, read = true, scrollPosition = SAVED_PERCENT),
        )

        val state = readerViewModel(Second.id).state.value

        assertEquals(0, state.initialPercent)
        assertTrue(state.isRead)
    }

    @Test
    fun withoutTheChapterListTheChapterOpensWithoutNeighbours() = runTest {
        listFails = true

        val state = readerViewModel(Second.id).state.value

        assertEquals(Second.id, state.chapter?.id)
        assertNull(state.previousChapter)
        assertNull(state.nextChapter)
        assertEquals(0, state.position)
    }

    @Test
    fun aChapterThatFailsToLoadShowsWhyInsteadOfLoading() = runTest {
        val state = readerViewModel(UNKNOWN_CHAPTER_ID).state.value

        assertFalse(state.isLoading)
        assertNull(state.chapter)
        assertEquals(OFFLINE_MESSAGE, state.error)
    }

    @Test
    fun openNextLoadsTheFollowingChapterThroughALoadingState() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.state.test {
            assertEquals(First.id, awaitItem().chapter?.id)

            viewModel.openNext()
            assertTrue(awaitItem().isLoading)

            val loaded = awaitItem()
            assertEquals(Second.id, loaded.chapter?.id)
            assertEquals(First, loaded.previousChapter)
            assertEquals(Third, loaded.nextChapter)
        }
    }

    @Test
    fun openPreviousOnTheFirstChapterChangesNothing() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.state.test {
            assertEquals(First.id, awaitItem().chapter?.id)

            viewModel.openPrevious()
            expectNoEvents()
        }
    }

    @Test
    fun reachingTheEndMarksTheChapterReadOnlyOnce() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.onScrollPercent(END_PERCENT)
        viewModel.onScrollPercent(END_PERCENT)

        assertTrue(viewModel.state.value.isRead)
        assertEquals(listOf(First.id), markedRead)
        assertEquals(listOf(First.id to END_PERCENT), savedPositions)
    }

    @Test
    fun theResumePositionIsSavedOnlyOnceTheReaderMovedEnough() = runTest {
        val viewModel = readerViewModel(First.id)

        listOf(10, 11, 12, 13).forEach(viewModel::onScrollPercent)

        assertEquals(listOf(First.id to 10, First.id to 13), savedPositions)
        assertTrue(markedRead.isEmpty())
    }

    @Test
    fun toggleFavoriteBookmarksTheChapterThenRemovesTheBookmark() = runTest {
        val viewModel = readerViewModel(First.id)

        viewModel.toggleFavorite()
        assertTrue(viewModel.state.value.isFavorite)
        assertEquals(listOf(First.id), added)

        viewModel.toggleFavorite()
        assertFalse(viewModel.state.value.isFavorite)
        assertEquals(listOf(First.id), removed)
    }

    private fun readerViewModel(chapterId: Long) = ReaderViewModel(
        repositories = ReaderRepositories(
            chapters = ChapterRepository(chapterApi),
            progress = ProgressRepository(progressApi),
            favorites = FavoriteRepository(favoriteApi),
            writeScope = CoroutineScope(mainDispatcherRule.dispatcher),
        ),
        novelId = NOVEL_ID,
        initialChapterId = chapterId,
    )
}
