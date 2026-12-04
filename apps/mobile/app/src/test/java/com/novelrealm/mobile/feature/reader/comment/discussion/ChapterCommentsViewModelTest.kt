package com.novelrealm.mobile.ui.reader.comment.discussion

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeGifApi
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentCountDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentReactionsDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentVotesDto
import com.novelrealm.mobile.data.remote.dto.discussion.GifAvailabilityDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.EmojiTallyDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val CHAPTER_ID = 7L
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val Reply = ChapterCommentDto(id = 21, userId = 30, pseudo = "Carole", body = "Réponse")
private val MyRoot = ChapterCommentDto(id = 1, userId = 10, pseudo = "Moi", body = "Le mien", mine = true)
private val AnsweredRoot =
    ChapterCommentDto(id = 2, userId = 20, pseudo = "Bob", body = "Racine", replies = listOf(Reply))
private val LaterRoot = ChapterCommentDto(id = 3, userId = 40, pseudo = "Dan", body = "Plus tard")

class ChapterCommentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var pages: List<List<ChapterCommentDto>> = emptyList()
    private var count = 0L
    private var failure: Exception? = null
    private val requestedPages = mutableListOf<Int>()

    /** The comments of one chapter, held in memory, read, deleted and reacted to as the server does. */
    private val commentApi = FakeCommentApi().apply {
        onGetComments = { _, page ->
            answer {
                requestedPages += page
                PageDto(content = pages.getOrElse(page) { emptyList() }, page = page, totalPages = pages.size)
            }
        }

        onGetCount = { CommentCountDto(count) }
        onReact = { commentId, body ->
            answer { CommentReactionsDto(commentId, listOf(EmojiTallyDto(body.emoji, 1)), listOf(body.emoji)) }
        }

        onVote = { commentId, body ->
            answer { CommentVotesDto(commentId, likes = 0, dislikes = 1, myVote = body.value) }
        }

        onDelete = { answer {} }
    }

    @Test
    fun theFirstPageTheTotalOfMessagesAndTheGifOfferLoadAtOnce() = runTest {
        pages = listOf(listOf(MyRoot, AnsweredRoot), listOf(LaterRoot))
        count = 4

        viewModel(gifAvailable = true).state.test {
            val state = awaitItem()

            assertFalse(state.isLoading)
            assertEquals(listOf(MyRoot, AnsweredRoot), state.threads)
            assertEquals(4L, state.total)
            assertFalse(state.endReached)
            assertTrue(state.gifAvailable)
        }
    }

    @Test
    fun aChapterNotKnownYetAsksNothing() = runTest {
        viewModel(chapterId = 0).state.test {
            assertFalse(awaitItem().isLoading)
            assertEquals(emptyList<Int>(), requestedPages)
        }
    }

    @Test
    fun aFailedLoadShowsWhyAndARetryLoadsAgain() = runTest {
        failure = IOException("offline")

        val viewModel = viewModel()

        viewModel.state.test {
            assertEquals(OFFLINE_MESSAGE, awaitItem().error)

            failure = null
            pages = listOf(listOf(MyRoot))
            viewModel.load()

            val reloaded = expectMostRecentItem()
            assertNull(reloaded.error)
            assertEquals(listOf(MyRoot), reloaded.threads)
        }
    }

    @Test
    fun seeingMoreAddsTheNextPageOnceAndStopsAtTheEnd() = runTest {
        pages = listOf(listOf(MyRoot, AnsweredRoot), listOf(AnsweredRoot, LaterRoot))

        val viewModel = viewModel()

        viewModel.state.test {
            viewModel.loadMore()

            val state = expectMostRecentItem()
            assertEquals(listOf(MyRoot, AnsweredRoot, LaterRoot), state.threads)
            assertTrue(state.endReached)

            viewModel.loadMore()
            assertEquals(listOf(0, 1), requestedPages)
        }
    }

    @Test
    fun deletingAnAnsweredRootLeavesATombstoneAndCountsOneLess() = runTest {
        pages = listOf(listOf(AnsweredRoot))
        count = 2

        val viewModel = viewModel()

        viewModel.state.test {
            viewModel.delete(AnsweredRoot, rootId = null)

            val state = expectMostRecentItem()
            assertTrue(state.threads.single().deleted)
            assertEquals(listOf(Reply), state.threads.single().replies)
            assertEquals(1L, state.total)
        }
    }

    @Test
    fun reactionsAndVotesShowWhatTheServerReturns() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.state.test {
            viewModel.react(commentId = 21, emoji = "🔥")
            viewModel.vote(commentId = 2, value = -1)

            val root = expectMostRecentItem().threads.single()
            assertEquals(listOf(EmojiTallyDto("🔥", 1)), root.replies.single().reactions)
            assertEquals(listOf("🔥"), root.replies.single().myReactions)
            assertEquals(1L, root.dislikes)
            assertEquals(-1, root.myVote)
        }
    }

    @Test
    fun aFailedActionLeavesTheThreadsAndShowsWhy() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.state.test {
            failure = IOException("offline")
            viewModel.react(commentId = 2, emoji = "🔥")

            val state = expectMostRecentItem()
            assertEquals(OFFLINE_MESSAGE, state.actionError)
            assertEquals(listOf(AnsweredRoot), state.threads)
        }
    }

    @Test
    fun aFailedActionOnTheListIsNotTheComposersAndTheNextActionClearsIt() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()
        failure = IOException("offline")
        viewModel.vote(commentId = 2, value = 1)

        viewModel.composer.startNewThread()
        assertEquals(OFFLINE_MESSAGE, viewModel.state.value.actionError)
        assertNull(viewModel.state.value.sendError)

        failure = null
        viewModel.react(commentId = 2, emoji = "🔥")
        assertNull(viewModel.state.value.actionError)
    }

    private fun viewModel(chapterId: Long = CHAPTER_ID, gifAvailable: Boolean = false) = ChapterCommentsViewModel(
        chapterId = chapterId,
        commentRepository = CommentRepository(commentApi),
        userRepository = UserRepository(FakeUserApi()),
        gifRepository = GifRepository(FakeGifApi().apply { onAvailability = { GifAvailabilityDto(gifAvailable) } }),
    )

    private fun <T> answer(result: () -> T): T {
        failure?.let { throw it }

        return result()
    }
}
