package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.FakeGenreApi
import com.novelrealm.mobile.core.data.catalog.FakeNovelApi
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.FakeChapterFavoriteApi
import com.novelrealm.mobile.core.data.reading.FakeChapterProgressApi
import com.novelrealm.mobile.core.data.reading.FavoriteRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.reading.chapterFavorite
import com.novelrealm.mobile.core.data.reading.chapterProgress
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val NOVEL_ID = 1L

private val Novel = novelDetailResponse(id = NOVEL_ID, title = "Dune")

private val Chapters = (1..4).map { number ->
    chapterResponse(id = number * 10L, novelId = NOVEL_ID, chapterNumber = number)
}

/** Marking the chapters read or unread and bookmarking them, once the page has loaded. */
class NovelDetailViewModelProgressTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var storedProgress: List<ChapterProgressResponse> = emptyList()
    private var progressRefused = false
    private val batches = mutableListOf<BatchMarkChaptersReadRequest>()

    private val progressApi = FakeChapterProgressApi().apply {
        onNovelProgress = { storedProgress }
        onSetReadBatch = { body ->
            refuseIfAsked()
            batches += body
            emptyList()
        }

        onSetRead = { chapterId, body ->
            refuseIfAsked()
            chapterProgress(chapterId = chapterId, read = body.read)
        }
    }

    private var bookmarkRefused = false
    private val bookmarked = mutableListOf<Long>()

    private val favoriteApi = FakeChapterFavoriteApi().apply {
        onListForNovel = { novelId -> bookmarked.map { chapterFavorite(chapterId = it, novelId = novelId) } }
        onAdd = { chapterId ->
            if (bookmarkRefused) throw IOException("offline")
            bookmarked += chapterId
            chapterFavorite(chapterId = chapterId, novelId = NOVEL_ID)
        }

        onRemove = { chapterId -> bookmarked -= chapterId }
    }

    private val viewModel by lazy {
        NovelDetailViewModel(
            novelId = NOVEL_ID,
            novelRepository = NovelRepository(FakeNovelApi().apply { onFindById = { Novel } }, FakeGenreApi()),
            chapterRepository = ChapterRepository(FakeChapterApi().apply { onFindAllByNovel = { Chapters } }),
            progressRepository = ProgressRepository(progressApi),
            favoriteRepository = FavoriteRepository(favoriteApi),
            commentRepository = CommentRepository(FakeChapterCommentApi(), FakeChapterCommentFeedbackApi()),
        )
    }

    @Test
    fun markingUpToAChapterSendsEveryChapterUpToThisOneInOneBatch() = runTest {
        viewModel.onAction(NovelDetailAction.MarkReadUpTo(chapterId = 30L))

        assertEquals(listOf(BatchMarkChaptersReadRequest(listOf(10L, 20L, 30L), read = true)), batches)
        assertEquals(setOf(10L, 20L, 30L), viewModel.uiState.value.progress.filterValues { it.read }.keys)
    }

    @Test
    fun aRefusedBatchReloadsTheProgressTheServerHolds() = runTest {
        progressRefused = true
        storedProgress = listOf(chapterProgress(chapterId = 40L, read = true))

        viewModel.onAction(NovelDetailAction.MarkAllRead(read = true))

        assertEquals(mapOf(40L to ChapterProgress(chapterId = 40L, read = true)), viewModel.uiState.value.progress)
    }

    @Test
    fun aRefusedSingleToggleReloadsTheProgressTheServerHolds() = runTest {
        progressRefused = true
        storedProgress = listOf(chapterProgress(chapterId = 40L, read = true))

        viewModel.onAction(NovelDetailAction.MarkChapterRead(chapterId = 20L, read = true))

        assertEquals(mapOf(40L to ChapterProgress(chapterId = 40L, read = true)), viewModel.uiState.value.progress)
    }

    @Test
    fun markingUpToTheSelectionStopsAtTheHighestSelectedNumber() = runTest {
        select(20L, 10L)

        viewModel.onAction(NovelDetailAction.MarkReadUpToSelection)

        assertEquals(listOf(10L, 20L), batches.single().chapterIds)
    }

    @Test
    fun aBookmarkShowsAtOnceAndARefusalRestoresTheServerState() = runTest {
        viewModel.onAction(NovelDetailAction.ToggleBookmark(chapterId = 20L))
        assertEquals(setOf(20L), viewModel.uiState.value.favoriteChapterIds)

        bookmarkRefused = true
        viewModel.onAction(NovelDetailAction.ToggleBookmark(chapterId = 30L))

        assertEquals(setOf(20L), viewModel.uiState.value.favoriteChapterIds)
    }

    @Test
    fun theSelectionIsBookmarkedOneCallPerChapter() = runTest {
        select(10L, 40L)

        viewModel.onAction(NovelDetailAction.BookmarkSelected(bookmarked = true))

        assertEquals(listOf(10L, 40L), bookmarked)
        assertEquals(setOf(10L, 40L), viewModel.uiState.value.favoriteChapterIds)
    }

    private fun select(vararg chapterIds: Long) {
        chapterIds.forEach { id ->
            viewModel.onAction(NovelDetailAction.ChangeSelection(ChapterSelectionChange.Toggle(id)))
        }
    }

    private fun refuseIfAsked() {
        if (progressRefused) throw IOException("offline")
    }
}
