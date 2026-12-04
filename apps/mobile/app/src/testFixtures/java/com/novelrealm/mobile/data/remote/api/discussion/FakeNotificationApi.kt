package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.data.remote.dto.discussion.UnreadCountDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto

/**
 * A [NotificationApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeNotificationApi : NotificationApi {

    var onList: suspend (unreadOnly: Boolean, page: Int) -> PageDto<NotificationDto> = { _, _ -> PageDto() }
    var onUnreadCount: suspend () -> UnreadCountDto = { UnreadCountDto() }
    var onMarkRead: suspend (Long) -> Unit = {}
    var onMarkAllRead: suspend () -> Unit = {}

    override suspend fun list(unreadOnly: Boolean, page: Int, size: Int): PageDto<NotificationDto> =
        onList(unreadOnly, page)

    override suspend fun unreadCount(): UnreadCountDto = onUnreadCount()

    override suspend fun markRead(id: Long) = onMarkRead(id)

    override suspend fun markAllRead() = onMarkAllRead()
}
