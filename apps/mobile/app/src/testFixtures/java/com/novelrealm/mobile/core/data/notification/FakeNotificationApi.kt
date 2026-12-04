package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.client.model.UnreadCountResponse

/** What a list call asks, the seq it reads after and the size of its page included. */
data class NotificationQuery(val unreadOnly: Boolean, val after: Long, val page: Int, val size: Int)

/**
 * A [NotificationApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty. A filter or a page left out of a call fails it: the repository
 * always names both. [onQuery] sees the whole query of a list call, and hands the filter and the page to [onList].
 */
class FakeNotificationApi : NotificationApi {

    var onList: suspend (unreadOnly: Boolean, page: Int) -> PageResponseNotificationResponse =
        { _, _ -> notificationPage(emptyList()) }
    var onQuery: suspend (NotificationQuery) -> PageResponseNotificationResponse =
        { query -> onList(query.unreadOnly, query.page) }
    var onGet: suspend (Long) -> NotificationResponse = { notification(id = it) }
    var onUnreadCount: suspend () -> UnreadCountResponse = { UnreadCountResponse(0) }
    var onMarkRead: suspend (Long) -> Unit = {}
    var onMarkAllRead: suspend () -> Unit = {}

    override suspend fun list(
        unreadOnly: Boolean?,
        after: Long?,
        page: Int?,
        size: Int?,
    ): PageResponseNotificationResponse {
        val query = NotificationQuery(
            unreadOnly = checkNotNull(unreadOnly),
            after = checkNotNull(after),
            page = checkNotNull(page),
            size = checkNotNull(size),
        )

        return onQuery(query)
    }

    override suspend fun get(id: Long): NotificationResponse = onGet(id)

    override suspend fun unreadCount(): UnreadCountResponse = onUnreadCount()

    override suspend fun markRead(id: Long) = onMarkRead(id)

    override suspend fun markAllRead() = onMarkAllRead()
}
