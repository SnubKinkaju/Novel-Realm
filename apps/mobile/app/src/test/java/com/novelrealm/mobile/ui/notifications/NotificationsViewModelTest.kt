package com.novelrealm.mobile.ui.notifications

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.discussion.FakeNotificationApi
import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.data.remote.dto.discussion.UnreadCountDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.repository.discussion.NotificationRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private val REPLY = NotificationDto(id = 1, type = "COMMENT_REPLY")
private val MENTION = NotificationDto(id = 2, type = "MENTION")
private val CHAPTER = NotificationDto(id = 3, type = "NEW_CHAPTER", read = true)
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class NotificationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()
    private val pages = mutableMapOf<Pair<Boolean, Int>, PageDto<NotificationDto>>()
    private val requests = mutableListOf<Pair<Boolean, Int>>()

    @Before
    fun answerFromThePages() {
        notificationApi.onList = { unreadOnly, page ->
            requests += unreadOnly to page
            pages[unreadOnly to page] ?: PageDto()
        }
    }

    private fun viewModel() = NotificationsViewModel(NotificationRepository(notificationApi))

    @Test
    fun theFirstPageLoadsWithTheUnreadCount() = runTest {
        pages[false to 0] = PageDto(listOf(REPLY, MENTION), page = 0, totalPages = 2)
        notificationApi.onUnreadCount = { UnreadCountDto(2) }

        val state = viewModel().state.value

        assertFalse(state.isLoading)
        assertEquals(listOf(REPLY, MENTION), state.notifications)
        assertFalse(state.endReached)
        assertEquals(2L, state.unreadCount)
    }

    @Test
    fun loadMoreAppendsTheNextPageWithoutRepeatsUntilTheEnd() = runTest {
        pages[false to 0] = PageDto(listOf(REPLY, MENTION), page = 0, totalPages = 2)
        pages[false to 1] = PageDto(listOf(MENTION, CHAPTER), page = 1, totalPages = 2)
        val viewModel = viewModel()

        viewModel.loadMore()
        viewModel.loadMore()

        assertEquals(listOf(REPLY, MENTION, CHAPTER), viewModel.state.value.notifications)
        assertTrue(viewModel.state.value.endReached)
        assertEquals(listOf(false to 0, false to 1), requests)
    }

    @Test
    fun theUnreadFilterReloadsFromTheFirstPage() = runTest {
        pages[true to 0] = PageDto(listOf(MENTION), page = 0, totalPages = 1)
        val viewModel = viewModel()

        viewModel.state.test {
            assertFalse(awaitItem().unreadOnly)
            viewModel.setUnreadOnly(true)

            assertTrue(awaitItem().unreadOnly)
            assertTrue(awaitItem().isLoading)
            assertEquals(listOf(MENTION), awaitItem().notifications)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(false to 0, true to 0), requests)
    }

    @Test
    fun aSlowAnswerToAnEarlierFilterNeverReplacesTheCurrentOne() = runTest {
        val unreadAnswer = CompletableDeferred<PageDto<NotificationDto>>()
        notificationApi.onList = { unreadOnly, _ ->
            if (unreadOnly) unreadAnswer.await() else PageDto(listOf(REPLY, CHAPTER), totalPages = 1)
        }
        val viewModel = viewModel()

        viewModel.setUnreadOnly(true)
        viewModel.setUnreadOnly(false)
        unreadAnswer.complete(PageDto(listOf(MENTION), totalPages = 1))

        assertFalse(viewModel.state.value.unreadOnly)
        assertEquals(listOf(REPLY, CHAPTER), viewModel.state.value.notifications)
    }

    @Test
    fun openingANotificationPutsItsDotOutBeforeTheServerAnswers() = runTest {
        pages[false to 0] = PageDto(listOf(REPLY, CHAPTER), page = 0, totalPages = 1)
        notificationApi.onUnreadCount = { UnreadCountDto(1) }
        val readIds = mutableListOf<Long>()
        notificationApi.onMarkRead = { readIds += it }
        val viewModel = viewModel()

        viewModel.markRead(REPLY)
        viewModel.markRead(CHAPTER)

        assertTrue(viewModel.state.value.notifications.all { it.read })
        assertEquals(0L, viewModel.state.value.unreadCount)
        assertEquals(listOf(REPLY.id), readIds)
    }

    @Test
    fun markAllReadPutsTheWholeBellOut() = runTest {
        pages[false to 0] = PageDto(listOf(REPLY, MENTION), page = 0, totalPages = 1)
        notificationApi.onUnreadCount = { UnreadCountDto(2) }
        var allReadCalls = 0
        notificationApi.onMarkAllRead = { allReadCalls += 1 }
        val viewModel = viewModel()

        viewModel.markAllRead()

        assertTrue(viewModel.state.value.notifications.all { it.read })
        assertEquals(0L, viewModel.state.value.unreadCount)
        assertEquals(1, allReadCalls)
    }

    @Test
    fun anUnreachableServerShowsWhyInPlaceOfTheList() = runTest {
        notificationApi.onList = { _, _ -> throw IOException("offline") }

        val state = viewModel().state.value

        assertFalse(state.isLoading)
        assertEquals(UNREACHABLE, state.error)
    }
}
