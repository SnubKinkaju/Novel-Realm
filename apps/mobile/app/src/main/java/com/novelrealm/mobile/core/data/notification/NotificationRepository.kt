package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/** The size of a page of the catch-up, which reads pages until one comes back shorter. */
const val CATCH_UP_PAGE_SIZE = 20

class NotificationRepository(private val notificationApi: NotificationApi) {

    suspend fun list(unreadOnly: Boolean, page: Int): ApiResult<PageResponseNotificationResponse> =
        safeApiCall { notificationApi.list(unreadOnly = unreadOnly, page = page) }

    /**
     * The unread notifications that came, or grew, after [after], the oldest first: one page of what the catch-up
     * shows, the next one asked from the seq of the last.
     */
    suspend fun unreadAfter(after: Long): ApiResult<List<NotificationResponse>> = safeApiCall {
        notificationApi.list(unreadOnly = true, after = after, page = 0, size = CATCH_UP_PAGE_SIZE).content
    }

    /** The seq of the newest notification of the user, 0 without any: where a first catch-up starts from. */
    suspend fun latestSeq(): ApiResult<Long> = safeApiCall {
        notificationApi.list(unreadOnly = false, after = 0L, page = 0, size = 1).content.firstOrNull()?.seq ?: 0L
    }

    /** The badge alone, cheap enough to ask each time the app comes back to the foreground. */
    suspend fun unreadCount(): ApiResult<Long> = safeApiCall { notificationApi.unreadCount().count }

    suspend fun markRead(id: Long): ApiResult<Unit> = safeApiCall { notificationApi.markRead(id) }

    suspend fun markAllRead(): ApiResult<Unit> = safeApiCall { notificationApi.markAllRead() }
}
