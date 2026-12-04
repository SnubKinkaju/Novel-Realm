package com.novelrealm.mobile.data.repository.discussion

import com.novelrealm.mobile.data.remote.api.discussion.NotificationApi
import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class NotificationRepository(private val notificationApi: NotificationApi) {

    suspend fun list(unreadOnly: Boolean, page: Int): ApiResult<PageDto<NotificationDto>> =
        safeApiCall { notificationApi.list(unreadOnly, page) }

    suspend fun unreadCount(): ApiResult<Long> = safeApiCall { notificationApi.unreadCount().count }

    suspend fun markRead(id: Long): ApiResult<Unit> = safeApiCall { notificationApi.markRead(id) }

    suspend fun markAllRead(): ApiResult<Unit> = safeApiCall { notificationApi.markAllRead() }
}
