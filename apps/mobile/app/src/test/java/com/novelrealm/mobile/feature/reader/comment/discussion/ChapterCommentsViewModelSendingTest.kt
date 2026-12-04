package com.novelrealm.mobile.feature.reader.comment.discussion

import app.cash.turbine.test
import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.CommentCountResponse
import com.novelrealm.client.model.CreateChapterCommentRequest
import com.novelrealm.client.model.UserSearchResponse
import com.novelrealm.mobile.core.data.account.FakeUserApi
import com.novelrealm.mobile.core.data.account.mentionCandidate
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val CHAPTER_ID = 7L
private const val CREATED_ID = 100L
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val Reply = chapterComment(id = 21, body = "Réponse").copy(userId = 30, pseudo = "Carole")
private val MyRoot = chapterComment(id = 1, body = "Le mien").copy(userId = 10, pseudo = "Moi", mine = true)
private val AnsweredRoot =
    chapterComment(id = 2, body = "Racine").copy(userId = 20, pseudo = "Bob", replies = listOf(Reply))

private val ReplyToCarole =
    ChapterCommentsAction.StartReply(rootId = 2, toUserId = 30, toPseudo = "Carole", mention = true)

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterCommentsViewModelSendingTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var pages: List<List<ChapterCommentResponse>> = emptyList()
    private var count = 0L
    private var failure: Exception? = null
    private val createRequests = mutableListOf<CreateChapterCommentRequest>()
    private val updates = mutableListOf<Pair<Long, String>>()

    /** The comments of one chapter, held in memory, written and edited as the server does. */
    private val commentApi = FakeChapterCommentApi().apply {
        onList = { _, page ->
            chapterCommentPage(pages.getOrElse(page) { emptyList() }, page = page, totalPages = pages.size)
        }

        onCount = { CommentCountResponse(count) }
        onCreate = { body ->
            failure?.let { throw it }
            createRequests += body
            chapterComment(id = CREATED_ID + createRequests.size - 1, body = body.body).copy(mine = true)
        }

        onUpdate = { commentId, body ->
            failure?.let { throw it }
            updates += commentId to body.body
            chapterComment(id = commentId, body = body.body).copy(edited = true, mine = true)
        }
    }

    private val searches = mutableListOf<String>()
    private val userApi = FakeUserApi().apply {
        onSearch = { query ->
            searches += query
            listOf(mentionCandidate(id = 30, pseudo = "Carole"))
        }
    }

    @Test
    fun aNewThreadGoesFirstAndClosesTheComposer() = runTest {
        pages = listOf(listOf(MyRoot))
        count = 1

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.StartNewThread)
            viewModel.onAction(ChapterCommentsAction.ChangeDraft("  Bravo  "))
            viewModel.onAction(ChapterCommentsAction.Send)

            val state = expectMostRecentItem()
            val expected = CreateChapterCommentRequest(body = "Bravo", mentionedUserIds = emptyList())
            assertEquals(expected, createRequests.single())
            assertEquals(listOf(CREATED_ID, MyRoot.id), state.threads.map { it.id })
            assertEquals(2L, state.total)
            assertFalse(state.composerOpen)
            assertEquals("", state.draft)
        }
    }

    @Test
    fun replyingToAReplyMentionsItsAuthorUntilTheMentionIsErased() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ReplyToCarole)
            viewModel.onAction(ChapterCommentsAction.ChangeDraft("@Carole merci"))
            viewModel.onAction(ChapterCommentsAction.Send)
            viewModel.onAction(ReplyToCarole)
            viewModel.onAction(ChapterCommentsAction.ChangeDraft("merci"))
            viewModel.onAction(ChapterCommentsAction.Send)

            val requests = createRequests
            assertEquals(listOf(30L), requests[0].mentionedUserIds)
            assertEquals(2L, requests[0].parentId)
            assertEquals(emptyList<Long>(), requests[1].mentionedUserIds)
            assertEquals(3, expectMostRecentItem().threads.single().replies.size)
        }
    }

    @Test
    fun anEditReplacesTheMessageInItsThread() = runTest {
        pages = listOf(listOf(AnsweredRoot))

        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.StartEdit(Reply, rootId = 2))
            viewModel.onAction(ChapterCommentsAction.ChangeDraft("Réponse corrigée"))
            viewModel.onAction(ChapterCommentsAction.Send)

            val state = expectMostRecentItem()
            assertEquals(listOf(21L to "Réponse corrigée"), updates)
            assertEquals("Réponse corrigée", state.threads.single().replies.single().body)
            assertFalse(state.composerOpen)
        }
    }

    @Test
    fun aFailedSendKeepsTheComposerOpenWithItsText() = runTest {
        val viewModel = viewModel()

        viewModel.uiState.test {
            viewModel.onAction(ChapterCommentsAction.StartNewThread)
            viewModel.onAction(ChapterCommentsAction.ChangeDraft("Bravo"))
            failure = IOException("offline")
            viewModel.onAction(ChapterCommentsAction.Send)

            val state = expectMostRecentItem()
            assertTrue(state.composerOpen)
            assertFalse(state.isSending)
            assertEquals("Bravo", state.draft)
            assertEquals(OFFLINE_MESSAGE, state.sendError)
        }
    }

    @Test
    fun aSentMessageDropsTheMentionSearchStillWaiting() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(ChapterCommentsAction.StartNewThread)

        viewModel.onAction(ChapterCommentsAction.ChangeDraft("Merci @Car"))
        viewModel.onAction(ChapterCommentsAction.Send)
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS * 2)

        assertEquals(emptyList<String>(), searches)
        assertEquals(emptyList<UserSearchResponse>(), viewModel.uiState.value.mentionSuggestions)
    }

    private fun viewModel() = ChapterCommentsViewModel(
        chapterId = CHAPTER_ID,
        commentRepository = CommentRepository(commentApi, FakeChapterCommentFeedbackApi()),
        userRepository = userRepository(userApi = userApi),
        gifRepository = GifRepository(FakeGifApi()),
        chapterLiveRepository = chapterLiveRepository(),
    )
}
