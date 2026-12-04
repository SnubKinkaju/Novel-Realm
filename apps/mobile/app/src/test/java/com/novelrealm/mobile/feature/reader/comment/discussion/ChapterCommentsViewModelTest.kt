package com.novelrealm.mobile.feature.reader.comment.discussion

import app.cash.turbine.test
import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.CommentCountResponse
import com.novelrealm.client.model.CommentReactionsResponse
import com.novelrealm.client.model.CommentVotesResponse
import com.novelrealm.client.model.EmojiTallyResponse
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.discussion.chapterComment
import com.novelrealm.mobile.core.data.discussion.chapterCommentPage
import com.novelrealm.mobile.core.data.live.chapterLiveRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTER_ID = 7L
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val Reply = chapterComment(id = 21, body = "Réponse").copy(userId = 30, pseudo = "Carole")
private val MyRoot = chapterComment(id = 1, body = "Le mien").copy(userId = 10, pseudo = "Moi", mine = true)
private val AnsweredRoot =
    chapterComment(id = 2, body = "Racine").copy(userId = 20, pseudo = "Bob", replies = listOf(Reply))
private val LaterRoot = chapterComment(id = 3, body = "Plus tard").copy(userId = 40, pseudo = "Dan")

class ChapterCommentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var pages: List<List<ChapterCommentResponse>> = emptyList()
    private var count = 0L
    private var failure: Exception? = null
    private val requestedPages = mutableListOf<Int>()

    /** The comments of one chapter, held in memory, read, deleted and reacted to as the server does. */
    private val commentApi = FakeChapterCommentApi().apply {
        onList = { _, page ->
            answer {
                requestedPages += page
                chapterCommentPage(pages.getOrElse(page) { emptyList() }, page = page, totalPages = pages.size)
            }
        }

        onCount = { CommentCountResponse(count) }
        onDelete = { answer {} }
    }

    private val feedbackApi = FakeChapterCommentFeedbackApi().apply {
        onReact = { commentId, body ->
            answer {
                val tallies = listOf(EmojiTallyResponse(count = 1, emoji = body.emoji))
                CommentReactionsResponse(commentId = commentId, myReactions = listOf(body.emoji), reactions = tallies)
            }
        }

        onVote = { commentId, body ->
            answer { CommentVotesResponse(commentId = commentId, dislikes = 1, likes = 0, myVote = body.value) }
        }
    }

    @Test
    fun theFirstPageTheTotalOfMessagesAndTheGifOfferLoadAtOnce() = runTest {
        pages = listOf(listOf(MyRoot, AnsweredRoot), listOf(LaterRoot))
        count = 4

        viewModel(gifAvailable = true).uiState.test {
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
        viewModel(chapterId = 0).uiState.test {
            assertFalse(awaitItem().isLoading)
            assertEquals(emptyList<Int>(), requestedPages)
        }
    }

    @Test
    fun aFailedLoadShowsWhyAndARetryLoadsAgain() = runTest {
        failure = IOException("offline")

        val viewModel = viewModel()

        viewModel.uiState.test {
            assertEquals(OFFLINE_MESSAGE, awaitItem().error)

            failure = null
            pages = listOf(listOf(MyRoot))
            viewModel.onAction(ChapterCommentsAction.Retry)

            val reloaded = expectMostRecentItem()
            assertNull(reloaded.error)
            assertEquals(listOf(MyRoot), reloaded.threads)
        }
    }

    @Test
    fun seeingMoreAddsTheNextPageOnceAndStopsAtTheEnd() = runTest {
        pages = listOf(listOf(MyRoot, AnsweredRoot), listOf(AnsweredRoot, LaterRoot))

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.LoadMore)

            val state = expectMostRecentItem()
            assertEquals(listOf(MyRoot, AnsweredRoot, LaterRoot), state.threads)
            assertTrue(state.endReached)

            viewModel.onAction(ChapterCommentsAction.LoadMore)
            assertEquals(listOf(0, 1), requestedPages)
        }
    }

    @Test
    fun deletingAnAnsweredRootRemovesItsThreadAndCountsItsReplies() = runTest {
        pages = listOf(listOf(AnsweredRoot))
        count = 2

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.Delete(AnsweredRoot, rootId = null))

            val state = expectMostRecentItem()
            assertEquals(emptyList<ChapterCommentResponse>(), state.threads)
            assertEquals(0L, state.total)
        }
    }

    @Test
    fun reactionsAndVotesShowWhatTheServerReturns() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.React(commentId = 21, emoji = "🔥"))
            viewModel.onAction(ChapterCommentsAction.Vote(commentId = 2, value = -1))

            val root = expectMostRecentItem().threads.single()
            assertEquals(listOf(EmojiTallyResponse(count = 1, emoji = "🔥")), root.replies.single().reactions)
            assertEquals(listOf("🔥"), root.replies.single().myReactions)
            assertEquals(1L, root.dislikes)
            assertEquals(-1, root.myVote)
        }
    }

    @Test
    fun aFailedActionLeavesTheThreadsAndShowsWhy() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.uiState.test {
            failure = IOException("offline")
            viewModel.onAction(ChapterCommentsAction.React(commentId = 2, emoji = "🔥"))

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
        viewModel.onAction(ChapterCommentsAction.Vote(commentId = 2, value = 1))

        viewModel.onAction(ChapterCommentsAction.StartNewThread)
        assertEquals(OFFLINE_MESSAGE, viewModel.uiState.value.actionError)
        assertNull(viewModel.uiState.value.sendError)

        failure = null
        viewModel.onAction(ChapterCommentsAction.React(commentId = 2, emoji = "🔥"))
        assertNull(viewModel.uiState.value.actionError)
    }

    private fun viewModel(chapterId: Long = CHAPTER_ID, gifAvailable: Boolean = false) = ChapterCommentsViewModel(
        chapterId = chapterId,
        commentRepository = CommentRepository(commentApi, feedbackApi),
        userRepository = userRepository(),
        gifRepository = GifRepository(
            FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(gifAvailable) } },
        ),
        chapterLiveRepository = chapterLiveRepository(),
    )

    private fun <T> answer(result: () -> T): T {
        failure?.let { throw it }

        return result()
    }
}
