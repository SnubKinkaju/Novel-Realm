package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.NotificationApi
import com.novelrealm.client.model.PageResponseNotificationResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class NotificationRepository(private val notificationApi: NotificationApi) {

    suspend fun list(unreadOnly: Boolean, page: Int): ApiResult<PageResponseNotificationResponse> =
        safeApiCall { notificationApi.list(unreadOnly = unreadOnly, page = page) }

    /** The badge alone, cheap enough to ask each time the app comes back to the foreground. */
    suspend fun unreadCount(): ApiResult<Long> = safeApiCall { notificationApi.unreadCount().count }

    suspend fun markRead(id: Long): ApiResult<Unit> = safeApiCall { notificationApi.markRead(id) }

    suspend fun markAllRead(): ApiResult<Unit> = safeApiCall { notificationApi.markAllRead() }
}
