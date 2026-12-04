package com.novelrealm.mobile.feature.inbox.mycomments

import app.cash.turbine.test
import com.novelrealm.client.model.Kind
import com.novelrealm.client.model.PageResponseMyCommentResponse
import com.novelrealm.mobile.core.data.activity.FakeMyCommentsApi
import com.novelrealm.mobile.core.data.activity.MyCommentRepository
import com.novelrealm.mobile.core.data.activity.myComment
import com.novelrealm.mobile.core.data.activity.myCommentPage
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val CHAPTER_ONE = myComment(Kind.CHAPTER, id = 1)
private val PASSAGE_ONE = myComment(Kind.PASSAGE, id = 1)
private val CHAPTER_TWO = myComment(Kind.CHAPTER, id = 2)
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class MyCommentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mutableMapOf<Int, PageResponseMyCommentResponse>()
    private val requestedPages = mutableListOf<Int>()
    private var feedOffline = false
    private val deletedComments = mutableListOf<Long>()
    private var commentsOffline = false
    private val deletedPassageComments = mutableListOf<Long>()

    private val myCommentsApi = FakeMyCommentsApi().apply {
        onList = { page ->
            if (feedOffline) throw IOException("offline")
            requestedPages += page
            pages[page] ?: myCommentPage(emptyList())
        }
    }

    private val commentApi = FakeChapterCommentApi().apply {
        onDelete = { commentId ->
            if (commentsOffline) throw IOException("offline")
            deletedComments += commentId
        }
    }

    private val passageCommentApi = FakePassageCommentApi().apply { onDelete = { deletedPassageComments += it } }

    private fun createViewModel() = MyCommentsViewModel(
        MyCommentRepository(myCommentsApi),
        CommentRepository(commentApi, FakeChapterCommentFeedbackApi()),
        PassageRepository(FakePassageActivityApi(), passageCommentApi),
    )

    @Test
    fun theFeedLoadsOnceWhenItsPanelCreatesTheViewModel() = runTest {
        pages[0] = myCommentPage(listOf(CHAPTER_ONE, PASSAGE_ONE))
        assertTrue(requestedPages.isEmpty())

        val viewModel = createViewModel()

        assertEquals(listOf(0), requestedPages)
        assertEquals(listOf(CHAPTER_ONE, PASSAGE_ONE), viewModel.uiState.value.comments)
        assertEquals(2L, viewModel.uiState.value.total)
        assertTrue(viewModel.uiState.value.endReached)
    }

    @Test
    fun loadMoreKeepsTwoCommentsOfTheSameIdButDifferentKinds() = runTest {
        pages[0] = myCommentPage(listOf(CHAPTER_ONE), totalPages = 2)
        pages[1] = myCommentPage(listOf(CHAPTER_ONE, PASSAGE_ONE, CHAPTER_TWO), page = 1, totalPages = 2)

        val viewModel = createViewModel()

        viewModel.onAction(MyCommentsAction.LoadMore)

        assertEquals(listOf(CHAPTER_ONE, PASSAGE_ONE, CHAPTER_TWO), viewModel.uiState.value.comments)
        assertTrue(viewModel.uiState.value.endReached)
    }

    @Test
    fun eachCommentIsDeletedByTheRouteOfItsKind() = runTest {
        pages[0] = myCommentPage(listOf(CHAPTER_ONE, PASSAGE_ONE))

        val viewModel = createViewModel()

        viewModel.onAction(MyCommentsAction.Delete(PASSAGE_ONE))
        viewModel.onAction(MyCommentsAction.Delete(CHAPTER_ONE))

        assertEquals(listOf(PASSAGE_ONE.id), deletedPassageComments)
        assertEquals(listOf(CHAPTER_ONE.id), deletedComments)
        assertTrue(viewModel.uiState.value.comments.isEmpty())
        assertEquals(0L, viewModel.uiState.value.total)
    }

    @Test
    fun aRefusedDeletionKeepsTheCommentAndSaysWhyUntilShown() = runTest {
        pages[0] = myCommentPage(listOf(CHAPTER_ONE))

        val viewModel = createViewModel()
        commentsOffline = true

        viewModel.uiState.test {
            assertNull(awaitItem().actionError)
            viewModel.onAction(MyCommentsAction.Delete(CHAPTER_ONE))

            val failed = awaitItem()
            assertEquals(UNREACHABLE, failed.actionError)
            assertEquals(listOf(CHAPTER_ONE), failed.comments)

            viewModel.onAction(MyCommentsAction.ActionErrorShown)
            assertNull(awaitItem().actionError)
        }
    }

    @Test
    fun anUnreachableServerShowsWhyInPlaceOfTheFeed() = runTest {
        feedOffline = true

        val viewModel = createViewModel()

        assertEquals(UNREACHABLE, viewModel.uiState.value.error)
    }
}
