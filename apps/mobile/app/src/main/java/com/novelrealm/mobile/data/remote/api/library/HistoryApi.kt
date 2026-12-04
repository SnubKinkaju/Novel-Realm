package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.data.remote.dto.paging.DEFAULT_PAGE_SIZE
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface HistoryApi {

    @GET("api/history")
    suspend fun getHistory(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = DEFAULT_PAGE_SIZE,
    ): PageDto<HistoryEntryDto>

    @DELETE("api/history")
    suspend fun clearAll()

    @DELETE("api/history/novels/{novelId}")
    suspend fun clearNovel(@Path("novelId") novelId: Long)
}
