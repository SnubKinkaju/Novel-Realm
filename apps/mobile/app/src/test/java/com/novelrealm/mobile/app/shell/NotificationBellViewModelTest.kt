package com.novelrealm.mobile.app.shell

import app.cash.turbine.test
import com.novelrealm.client.model.UnreadCountResponse
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class NotificationBellViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()
    private val pushStore = PushStore(InMemorySharedPreferences())

    // Built once the rule set the main dispatcher: it starts to follow the pushes at once.
    private val viewModel by lazy { NotificationBellViewModel(NotificationRepository(notificationApi), pushStore) }

    @Test
    fun refreshShowsTheUnreadCountOfTheServer() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(4) }

        viewModel.uiState.test {
            assertEquals(0L, awaitItem().unreadCount)
            viewModel.onAction(NotificationBellAction.Refresh)
            assertEquals(4L, awaitItem().unreadCount)
        }
    }

    @Test
    fun aPushThatArrivesAsksTheCountAgain() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(2) }
        assertEquals(0L, viewModel.uiState.value.unreadCount)

        pushStore.recordSeq(51)

        assertEquals(2L, viewModel.uiState.value.unreadCount)
    }

    @Test
    fun aFailedRefreshKeepsThePreviousCount() = runTest {
        notificationApi.onUnreadCount = { UnreadCountResponse(3) }
        viewModel.onAction(NotificationBellAction.Refresh)

        notificationApi.onUnreadCount = { throw IOException("offline") }
        viewModel.onAction(NotificationBellAction.Refresh)

        assertEquals(3L, viewModel.uiState.value.unreadCount)
    }
}
