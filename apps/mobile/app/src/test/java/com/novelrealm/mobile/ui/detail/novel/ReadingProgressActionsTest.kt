package com.novelrealm.mobile.ui.detail.novel

import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.api.library.FakeFavoriteApi
import com.novelrealm.mobile.data.remote.api.library.FakeProgressApi
import com.novelrealm.mobile.data.remote.dto.catalog.ChapterDto
import com.novelrealm.mobile.data.remote.dto.library.BatchMarkChaptersReadRequestDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterFavoriteDto
import com.novelrealm.mobile.data.remote.dto.library.ChapterProgressDto
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.library.FavoriteRepository
import com.novelrealm.mobile.data.repository.library.ProgressRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.ui.detail.selection.ChapterSelection
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private const val NOVEL_ID = 1L

private val Chapters = (1..4).map { number ->
    ChapterDto(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

class ReadingProgressActionsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var storedProgress: List<ChapterProgressDto> = emptyList()
    private var progressRefused = false
    private val batches = mutableListOf<BatchMarkChaptersReadRequestDto>()

    private val progressApi = FakeProgressApi().apply {
        onGetNovelProgress = { storedProgress }
        onMarkBatch = { body ->
            refuseIfAsked()
            batches += body
            emptyList()
        }
        onMarkRead = { chapterId, body ->
            refuseIfAsked()
            ChapterProgressDto(chapterId = chapterId, read = body.read)
        }
    }

    private var bookmarkRefused = false
    private val bookmarked = mutableListOf<Long>()

    private val favoriteApi = FakeFavoriteApi().apply {
        onGetForNovel = { novelId -> bookmarked.map { ChapterFavoriteDto(chapterId = it, novelId = novelId) } }
        onAdd = { chapterId ->
            if (bookmarkRefused) throw IOException("offline")
            bookmarked += chapterId
            ChapterFavoriteDto(chapterId = chapterId, novelId = NOVEL_ID)
        }
        onRemove = { chapterId -> bookmarked -= chapterId }
    }
    private val state = MutableStateFlow(NovelDetailUiState(isLoading = false, chapters = Chapters))

    private val actions = ReadingProgressActions(
        novelId = NOVEL_ID,
        repositories = ReadingRepositories(
            progress = ProgressRepository(progressApi),
            favorite = FavoriteRepository(favoriteApi),
            comment = CommentRepository(FakeCommentApi()),
        ),
        state = state,
        scope = CoroutineScope(mainDispatcherRule.dispatcher),
    )

    @Test
    fun markUpToReadSendsEveryChapterUpToThisOneInOneBatch() = runTest {
        actions.markUpToRead(chapterId = 30L)

        assertEquals(listOf(BatchMarkChaptersReadRequestDto(listOf(10L, 20L, 30L), read = true)), batches)
        assertEquals(setOf(10L, 20L, 30L), state.value.progress.filterValues { it.read }.keys)
    }

    @Test
    fun aRefusedBatchReloadsTheProgressTheServerHolds() = runTest {
        progressRefused = true
        storedProgress = listOf(ChapterProgressDto(chapterId = 40L, read = true))

        actions.markAllChapters(read = true)

        assertEquals(mapOf(40L to ChapterProgressDto(chapterId = 40L, read = true)), state.value.progress)
    }

    @Test
    fun aRefusedSingleToggleReloadsTheProgressTheServerHolds() = runTest {
        progressRefused = true
        storedProgress = listOf(ChapterProgressDto(chapterId = 40L, read = true))

        actions.markChapterRead(chapterId = 20L, read = true)

        assertEquals(mapOf(40L to ChapterProgressDto(chapterId = 40L, read = true)), state.value.progress)
    }

    @Test
    fun markUpToSelectionStopsAtTheHighestSelectedNumber() = runTest {
        state.value = state.value.copy(selection = ChapterSelection(selectedIds = setOf(20L, 10L)))

        actions.markUpToSelection()

        assertEquals(listOf(10L, 20L), batches.single().chapterIds)
    }

    @Test
    fun aBookmarkShowsAtOnceAndARefusalRestoresTheServerState() = runTest {
        actions.toggleChapterFavorite(chapterId = 20L)
        assertEquals(setOf(20L), state.value.favoriteChapterIds)

        bookmarkRefused = true
        actions.toggleChapterFavorite(chapterId = 30L)

        assertEquals(setOf(20L), state.value.favoriteChapterIds)
    }

    @Test
    fun theSelectionIsBookmarkedOneCallPerChapter() = runTest {
        state.value = state.value.copy(selection = ChapterSelection(selectedIds = setOf(10L, 40L)))

        actions.setSelectedFavorite(favorite = true)

        assertEquals(listOf(10L, 40L), bookmarked)
        assertEquals(setOf(10L, 40L), state.value.favoriteChapterIds)
    }

    private fun refuseIfAsked() {
        if (progressRefused) throw IOException("offline")
    }
}
