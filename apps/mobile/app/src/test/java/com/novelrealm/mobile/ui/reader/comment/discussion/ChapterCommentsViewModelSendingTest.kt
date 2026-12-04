package com.novelrealm.mobile.ui.reader.comment.discussion

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeGifApi
import com.novelrealm.mobile.data.remote.dto.account.UserSearchDto
import com.novelrealm.mobile.data.remote.dto.discussion.ChapterCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.CommentCountDto
import com.novelrealm.mobile.data.remote.dto.discussion.CreateCommentRequestDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val CHAPTER_ID = 7L
private const val CREATED_ID = 100L
private const val OFFLINE_MESSAGE = "Impossible de joindre le serveur. Vérifie ta connexion."

private val Reply = ChapterCommentDto(id = 21, userId = 30, pseudo = "Carole", body = "Réponse")
private val MyRoot = ChapterCommentDto(id = 1, userId = 10, pseudo = "Moi", body = "Le mien", mine = true)
private val AnsweredRoot =
    ChapterCommentDto(id = 2, userId = 20, pseudo = "Bob", body = "Racine", replies = listOf(Reply))

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterCommentsViewModelSendingTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var pages: List<List<ChapterCommentDto>> = emptyList()
    private var count = 0L
    private var failure: Exception? = null
    private val createRequests = mutableListOf<CreateCommentRequestDto>()
    private val updates = mutableListOf<Pair<Long, String>>()

    /** The comments of one chapter, held in memory, written and edited as the server does. */
    private val commentApi = FakeCommentApi().apply {
        onGetComments = { _, page ->
            PageDto(content = pages.getOrElse(page) { emptyList() }, page = page, totalPages = pages.size)
        }
        onGetCount = { CommentCountDto(count) }
        onCreate = { body ->
            failure?.let { throw it }
            createRequests += body
            ChapterCommentDto(id = CREATED_ID + createRequests.size - 1, body = body.body, mine = true)
        }
        onUpdate = { commentId, body ->
            failure?.let { throw it }
            updates += commentId to body.body
            ChapterCommentDto(id = commentId, body = body.body, edited = true, mine = true)
        }
    }

    private val searches = mutableListOf<String>()
    private val userApi = FakeUserApi().apply {
        onSearch = { query ->
            searches += query
            listOf(UserSearchDto(id = 30, pseudo = "Carole"))
        }
    }

    @Test
    fun aNewThreadGoesFirstAndClosesTheComposer() = runTest {
        pages = listOf(listOf(MyRoot))
        count = 1
        val viewModel = viewModel()

        viewModel.state.test {
            viewModel.composer.startNewThread()
            viewModel.composer.setDraft("  Bravo  ")
            viewModel.send()

            val state = expectMostRecentItem()
            assertEquals(CreateCommentRequestDto(body = "Bravo"), createRequests.single())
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

        viewModel.state.test {
            viewModel.composer.startReply(rootId = 2, toUserId = 30, toPseudo = "Carole", mention = true)
            viewModel.composer.setDraft("@Carole merci")
            viewModel.send()
            viewModel.composer.startReply(rootId = 2, toUserId = 30, toPseudo = "Carole", mention = true)
            viewModel.composer.setDraft("merci")
            viewModel.send()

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

        viewModel.state.test {
            viewModel.composer.startEdit(Reply, rootId = 2)
            viewModel.composer.setDraft("Réponse corrigée")
            viewModel.send()

            val state = expectMostRecentItem()
            assertEquals(listOf(21L to "Réponse corrigée"), updates)
            assertEquals("Réponse corrigée", state.threads.single().replies.single().body)
            assertFalse(state.composerOpen)
        }
    }

    @Test
    fun aFailedSendKeepsTheComposerOpenWithItsText() = runTest {
        val viewModel = viewModel()

        viewModel.state.test {
            viewModel.composer.startNewThread()
            viewModel.composer.setDraft("Bravo")
            failure = IOException("offline")
            viewModel.send()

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
        viewModel.composer.startNewThread()

        viewModel.composer.setDraft("Merci @Car")
        viewModel.send()
        advanceTimeBy(MENTION_SEARCH_DEBOUNCE_MILLIS * 2)

        assertEquals(emptyList<String>(), searches)
        assertEquals(emptyList<UserSearchDto>(), viewModel.state.value.mentionSuggestions)
    }

    private fun viewModel() = ChapterCommentsViewModel(
        chapterId = CHAPTER_ID,
        commentRepository = CommentRepository(commentApi),
        userRepository = UserRepository(userApi),
        gifRepository = GifRepository(FakeGifApi()),
    )
}
