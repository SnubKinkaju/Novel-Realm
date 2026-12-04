package com.novelrealm.mobile.data.remote.api.discussion

import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.data.remote.dto.discussion.UnreadCountDto
import com.novelrealm.mobile.data.remote.dto.paging.DEFAULT_PAGE_SIZE
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface NotificationApi {

    @GET("api/notifications")
    suspend fun list(
        @Query("unreadOnly") unreadOnly: Boolean = false,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = DEFAULT_PAGE_SIZE,
    ): PageDto<NotificationDto>

    /** The badge alone, cheap enough to ask each time the app comes back to the foreground. */
    @GET("api/notifications/unread-count")
    suspend fun unreadCount(): UnreadCountDto

    @POST("api/notifications/{id}/read")
    suspend fun markRead(@Path("id") id: Long)

    @POST("api/notifications/read-all")
    suspend fun markAllRead()
}
