package com.novelrealm.mobile.app.notify.catchup

import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.notificationRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class NotificationShadeTest {

    private val api = FakeNotificationApi()
    private val posted = mutableListOf(4L, 5L, 6L)
    private val dismissed = mutableListOf<Set<Long>>()
    private val shade = NotificationShade(notificationRepository(api), { posted.toList() }, dismissed::add)

    @Test
    fun aReadAndADeletedNotificationLeaveTheShadeWhileANewArrivalStays() = runTest {
        api.onUnreadIds = { ids ->
            assertEquals(listOf(4L, 5L, 6L), ids)
            posted.add(7L)
            listOf(5L)
        }

        assertTrue(shade.reconcile())
        assertEquals(listOf(setOf(4L, 6L)), dismissed)
    }

    @Test
    fun checkingOnlyDirectAlertsCanAskTheWorkerToRetry() = runTest {
        val onlyDirect = NotificationShade(notificationRepository(api), { emptyList() }, dismissed::add) { false }

        assertFalse(onlyDirect.reconcile())
        assertEquals(listOf(emptySet<Long>()), dismissed)
    }

    @Test
    fun anUnreachableServerKeepsThePostedNotificationsForRetry() = runTest {
        api.onUnreadIds = { throw IOException("offline") }

        var directChecked = false
        val combined = NotificationShade(notificationRepository(api), { posted }, dismissed::add) {
            directChecked = true
            true
        }

        assertFalse(combined.reconcile())
        assertTrue(directChecked)
        assertTrue(dismissed.isEmpty())
    }
}
