package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.client.model.UnreadCountResponse

/**
 * A [NotificationApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty. A filter or a page left out of a call fails it: the repository
 * always names both.
 */
class FakeNotificationApi : NotificationApi {

    var onList: suspend (unreadOnly: Boolean, page: Int) -> PageResponseNotificationResponse =
        { _, _ -> notificationPage(emptyList()) }
    var onGet: suspend (Long) -> NotificationResponse = { notification(id = it) }
    var onUnreadCount: suspend () -> UnreadCountResponse = { UnreadCountResponse(0) }
    var onMarkRead: suspend (Long) -> Unit = {}
    var onMarkAllRead: suspend () -> Unit = {}

    override suspend fun list(
        unreadOnly: Boolean?,
        after: Long?,
        page: Int?,
        size: Int?,
    ): PageResponseNotificationResponse = onList(checkNotNull(unreadOnly), checkNotNull(page))

    override suspend fun get(id: Long): NotificationResponse = onGet(id)

    override suspend fun unreadCount(): UnreadCountResponse = onUnreadCount()

    override suspend fun markRead(id: Long) = onMarkRead(id)

    override suspend fun markAllRead() = onMarkAllRead()
}
