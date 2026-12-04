package com.novelrealm.mobile.feature.inbox.overview

import app.cash.turbine.test
import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.client.model.UnreadCountResponse
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.notification
import com.novelrealm.mobile.core.data.notification.notificationPage
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val REPLY = notification(id = 1)
private val MENTION = notification(id = 2).copy(type = NotificationType.MENTION)
private val CHAPTER = notification(id = 3, read = true).copy(type = NotificationType.NEW_CHAPTER)
private const val UNREACHABLE = "Impossible de joindre le serveur. Vérifie ta connexion."

class InboxViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()
    private val pages = mutableMapOf<Pair<Boolean, Int>, PageResponseNotificationResponse>()
    private val requests = mutableListOf<Pair<Boolean, Int>>()

    @Before
    fun answerFromThePages() {
        notificationApi.onList = { unreadOnly, page ->
            requests += unreadOnly to page
            pages[unreadOnly to page] ?: notificationPage(emptyList())
        }
    }

    private fun viewModel() = InboxViewModel(NotificationRepository(notificationApi))

    @Test
    fun theFirstPageLoadsWithTheUnreadCount() = runTest {
        pages[false to 0] = notificationPage(listOf(REPLY, MENTION), page = 0, totalPages = 2)
        notificationApi.onUnreadCount = { UnreadCountResponse(2) }

        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(REPLY, MENTION), state.notifications)
        assertFalse(state.endReached)
        assertEquals(2L, state.unreadCount)
    }

    @Test
    fun loadMoreAppendsTheNextPageWithoutRepeatsUntilTheEnd() = runTest {
        pages[false to 0] = notificationPage(listOf(REPLY, MENTION), page = 0, totalPages = 2)
        pages[false to 1] = notificationPage(listOf(MENTION, CHAPTER), page = 1, totalPages = 2)

        val viewModel = viewModel()

        viewModel.onAction(InboxAction.LoadMore)
        viewModel.onAction(InboxAction.LoadMore)

        assertEquals(listOf(REPLY, MENTION, CHAPTER), viewModel.uiState.value.notifications)
        assertTrue(viewModel.uiState.value.endReached)
        assertEquals(listOf(false to 0, false to 1), requests)
    }

    @Test
    fun theUnreadFilterReloadsFromTheFirstPage() = runTest {
        pages[true to 0] = notificationPage(listOf(MENTION))

        val viewModel = viewModel()

        viewModel.uiState.test {
            assertFalse(awaitItem().unreadOnly)
            viewModel.onAction(InboxAction.ShowUnreadOnly(true))

            assertTrue(awaitItem().unreadOnly)
            assertTrue(awaitItem().isLoading)
            assertEquals(listOf(MENTION), awaitItem().notifications)
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(listOf(false to 0, true to 0), requests)
    }

    @Test
    fun aSlowAnswerToAnEarlierFilterNeverReplacesTheCurrentOne() = runTest {
        val unreadAnswer = CompletableDeferred<PageResponseNotificationResponse>()
        notificationApi.onList = { unreadOnly, _ ->
            if (unreadOnly) unreadAnswer.await() else notificationPage(listOf(REPLY, CHAPTER))
        }

        val viewModel = viewModel()

        viewModel.onAction(InboxAction.ShowUnreadOnly(true))
        viewModel.onAction(InboxAction.ShowUnreadOnly(false))
        unreadAnswer.complete(notificationPage(listOf(MENTION)))

        assertFalse(viewModel.uiState.value.unreadOnly)
        assertEquals(listOf(REPLY, CHAPTER), viewModel.uiState.value.notifications)
    }

    @Test
    fun openingANotificationPutsItsDotOutBeforeTheServerAnswers() = runTest {
        pages[false to 0] = notificationPage(listOf(REPLY, CHAPTER))
        notificationApi.onUnreadCount = { UnreadCountResponse(1) }

        val readIds = mutableListOf<Long>()
        notificationApi.onMarkRead = { readIds += it }

        val viewModel = viewModel()

        viewModel.onAction(InboxAction.OpenNotification(REPLY))
        viewModel.onAction(InboxAction.OpenNotification(CHAPTER))

        assertTrue(viewModel.uiState.value.notifications.all { it.read })
        assertEquals(0L, viewModel.uiState.value.unreadCount)
        assertEquals(listOf(REPLY.id), readIds)
    }

    @Test
    fun markAllReadPutsTheWholeBellOut() = runTest {
        pages[false to 0] = notificationPage(listOf(REPLY, MENTION))
        notificationApi.onUnreadCount = { UnreadCountResponse(2) }

        var allReadCalls = 0
        notificationApi.onMarkAllRead = { allReadCalls += 1 }

        val viewModel = viewModel()

        viewModel.onAction(InboxAction.MarkAllRead)

        assertTrue(viewModel.uiState.value.notifications.all { it.read })
        assertEquals(0L, viewModel.uiState.value.unreadCount)
        assertEquals(1, allReadCalls)
    }

    @Test
    fun anUnreachableServerShowsWhyInPlaceOfTheList() = runTest {
        notificationApi.onList = { _, _ -> throw IOException("offline") }

        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(UNREACHABLE, state.error)
    }
}
