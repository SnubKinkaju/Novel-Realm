package com.novelrealm.mobile.data.remote.api.catalog

import com.novelrealm.mobile.data.remote.dto.catalog.GenreDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.paging.DEFAULT_PAGE_SIZE
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

interface NovelApi {

    /** [filters] holds the query parameters of a `NovelFiltersDto`, from its `toQueryMap()`. */
    @GET("api/novels")
    suspend fun getNovels(
        @QueryMap filters: Map<String, String>,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = DEFAULT_PAGE_SIZE,
    ): PageDto<NovelDto>

    @GET("api/novels/{id}")
    suspend fun getNovel(@Path("id") id: Long): NovelDetailDto

    @GET("api/genres")
    suspend fun getGenres(): List<GenreDto>
}
