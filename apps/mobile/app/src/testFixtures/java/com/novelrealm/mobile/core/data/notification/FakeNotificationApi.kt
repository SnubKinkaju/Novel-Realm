package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.api.SocialInboxApi
import com.novelrealm.client.model.NotificationReadResponse
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.client.model.SocialInboxResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.client.model.UnreadCountResponse

private const val MAX_INBOX_PAGE_SIZE = 50

/** What a list call asks, the seq it reads after and the size of its page included. */
data class NotificationQuery(val unreadOnly: Boolean, val after: Long, val page: Int, val size: Int)

/**
 * A [NotificationApi] that answers each call through its `on...` handler, which a test replaces to answer, record,
 * fail or wait. A call no test set up answers empty. A filter or a page left out of a call fails it: the repository
 * always names both. [onQuery] sees the whole query of a list call, and hands the filter and the page to [onList].
 */
class FakeNotificationApi : NotificationApi, SocialInboxApi {
    var onInbox: suspend (Boolean, String?, Int) -> SocialInboxResponse = { _, _, _ ->
        SocialInboxResponse(emptyList(), null, onUnreadCount().count)
    }

    var onSocialRead: suspend (String) -> Unit = { id -> onMarkRead(id.removePrefix("bell-").toLong()) }

    override suspend fun notifications(unreadOnly: Boolean?, cursor: String?, limit: Int?): SocialInboxResponse {
        require(limit != null && limit in 1..MAX_INBOX_PAGE_SIZE)

        return onInbox(requireNotNull(unreadOnly), cursor, limit)
    }

    override suspend fun markRead(id: String) = onSocialRead(id)

    var onList: suspend (unreadOnly: Boolean, page: Int) -> PageResponseNotificationResponse =
        { _, _ -> notificationPage(emptyList()) }
    var onQuery: suspend (NotificationQuery) -> PageResponseNotificationResponse =
        { query -> onList(query.unreadOnly, query.page) }
    var onGet: suspend (Long) -> NotificationResponse = { notification(id = it) }
    var onUnreadCount: suspend () -> UnreadCountResponse = { UnreadCountResponse(0) }
    var onMarkRead: suspend (Long) -> Unit = {}
    var onMarkAllRead: suspend () -> Unit = {}
    var onMarkChapterRead: suspend (Long) -> NotificationReadResponse = { NotificationReadResponse(0, 0) }
    var onMarkCommentRead: suspend (SourceKind, Long) -> NotificationReadResponse =
        { _, _ -> NotificationReadResponse(0, 0) }
    var onUnreadIds: suspend (List<Long>) -> List<Long> = { it }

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

    override suspend fun markChapterRead(chapterId: Long) = onMarkChapterRead(chapterId)

    override suspend fun markCommentRead(kind: SourceKind, commentId: Long) = onMarkCommentRead(kind, commentId)

    override suspend fun unreadIds(ids: List<Long>) = onUnreadIds(ids)
}
