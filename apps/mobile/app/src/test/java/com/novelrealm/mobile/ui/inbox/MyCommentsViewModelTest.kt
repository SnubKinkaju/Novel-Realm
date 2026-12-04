package com.novelrealm.mobile.ui.inbox

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.account.FakeUserApi
import com.novelrealm.mobile.data.remote.api.discussion.FakeCommentApi
import com.novelrealm.mobile.data.remote.api.passage.FakePassageApi
import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.account.UserRepository
import com.novelrealm.mobile.data.repository.discussion.CommentRepository
import com.novelrealm.mobile.data.repository.passage.PassageRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val CHAPTER_ONE = MyCommentDto(kind = "CHAPTER", id = 1)
private val PASSAGE_ONE = MyCommentDto(kind = "PASSAGE", id = 1)
private val CHAPTER_TWO = MyCommentDto(kind = "CHAPTER", id = 2)
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class MyCommentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val pages = mutableMapOf<Int, PageDto<MyCommentDto>>()
    private val requestedPages = mutableListOf<Int>()
    private var feedOffline = false
    private val deletedComments = mutableListOf<Long>()
    private var commentsOffline = false
    private val deletedPassageComments = mutableListOf<Long>()

    private val userApi = FakeUserApi().apply {
        onGetMyComments = { page ->
            if (feedOffline) throw IOException("offline")
            requestedPages += page
            pages[page] ?: PageDto()
        }
    }
    private val commentApi = FakeCommentApi().apply {
        onDelete = { commentId ->
            if (commentsOffline) throw IOException("offline")
            deletedComments += commentId
        }
    }
    private val passageApi = FakePassageApi().apply { onDelete = { deletedPassageComments += it } }
    private val viewModel = MyCommentsViewModel(
        UserRepository(userApi),
        CommentRepository(commentApi),
        PassageRepository(passageApi),
    )

    @Test
    fun theFeedLoadsOnceWhenItsTabFirstOpens() = runTest {
        pages[0] = PageDto(listOf(CHAPTER_ONE, PASSAGE_ONE), page = 0, totalElements = 2, totalPages = 1)
        assertTrue(requestedPages.isEmpty())

        viewModel.open()
        viewModel.open()

        assertEquals(listOf(0), requestedPages)
        assertEquals(listOf(CHAPTER_ONE, PASSAGE_ONE), viewModel.state.value.comments)
        assertEquals(2L, viewModel.state.value.total)
        assertTrue(viewModel.state.value.endReached)
    }

    @Test
    fun loadMoreKeepsTwoCommentsOfTheSameIdButDifferentKinds() = runTest {
        pages[0] = PageDto(listOf(CHAPTER_ONE), page = 0, totalPages = 2)
        pages[1] = PageDto(listOf(CHAPTER_ONE, PASSAGE_ONE, CHAPTER_TWO), page = 1, totalPages = 2)
        viewModel.open()

        viewModel.loadMore()

        assertEquals(listOf(CHAPTER_ONE, PASSAGE_ONE, CHAPTER_TWO), viewModel.state.value.comments)
        assertTrue(viewModel.state.value.endReached)
    }

    @Test
    fun eachCommentIsDeletedByTheRouteOfItsKind() = runTest {
        pages[0] = PageDto(listOf(CHAPTER_ONE, PASSAGE_ONE), page = 0, totalElements = 2, totalPages = 1)
        viewModel.open()

        viewModel.delete(PASSAGE_ONE)
        viewModel.delete(CHAPTER_ONE)

        assertEquals(listOf(PASSAGE_ONE.id), deletedPassageComments)
        assertEquals(listOf(CHAPTER_ONE.id), deletedComments)
        assertTrue(viewModel.state.value.comments.isEmpty())
        assertEquals(0L, viewModel.state.value.total)
    }

    @Test
    fun aRefusedDeletionKeepsTheCommentAndSaysWhyUntilShown() = runTest {
        pages[0] = PageDto(listOf(CHAPTER_ONE), page = 0, totalElements = 1, totalPages = 1)
        viewModel.open()
        commentsOffline = true

        viewModel.state.test {
            assertNull(awaitItem().actionError)
            viewModel.delete(CHAPTER_ONE)

            val failed = awaitItem()
            assertEquals(UNREACHABLE, failed.actionError)
            assertEquals(listOf(CHAPTER_ONE), failed.comments)

            viewModel.actionErrorShown()
            assertNull(awaitItem().actionError)
        }
    }

    @Test
    fun anUnreachableServerShowsWhyInPlaceOfTheFeed() = runTest {
        feedOffline = true

        viewModel.open()

        assertEquals(UNREACHABLE, viewModel.state.value.error)
    }
}
