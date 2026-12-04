package com.novelrealm.mobile.ui.notifications

import app.cash.turbine.test
import com.novelrealm.mobile.data.remote.api.discussion.FakeNotificationApi
import com.novelrealm.mobile.data.remote.dto.discussion.UnreadCountDto
import com.novelrealm.mobile.data.repository.discussion.NotificationRepository
import com.novelrealm.mobile.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationBellViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notificationApi = FakeNotificationApi()
    private val viewModel = NotificationBellViewModel(NotificationRepository(notificationApi))

    @Test
    fun refreshShowsTheUnreadCountOfTheServer() = runTest {
        notificationApi.onUnreadCount = { UnreadCountDto(4) }

        viewModel.unreadCount.test {
            assertEquals(0L, awaitItem())
            viewModel.refresh()
            assertEquals(4L, awaitItem())
        }
    }

    @Test
    fun aFailedRefreshKeepsThePreviousCount() = runTest {
        notificationApi.onUnreadCount = { UnreadCountDto(3) }
        viewModel.refresh()

        notificationApi.onUnreadCount = { throw IOException("offline") }
        viewModel.refresh()

        assertEquals(3L, viewModel.unreadCount.value)
    }
}
