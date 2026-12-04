package com.novelrealm.mobile.data.repository.catalog

import com.novelrealm.mobile.data.remote.api.catalog.NovelApi
import com.novelrealm.mobile.data.remote.dto.catalog.GenreDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDetailDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelDto
import com.novelrealm.mobile.data.remote.dto.catalog.NovelFiltersDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class NovelRepository(private val novelApi: NovelApi) {

    suspend fun getNovels(page: Int, filters: NovelFiltersDto): ApiResult<PageDto<NovelDto>> =
        safeApiCall { novelApi.getNovels(filters.toQueryMap(), page = page) }

    suspend fun getNovelDetail(id: Long): ApiResult<NovelDetailDto> = safeApiCall { novelApi.getNovel(id) }

    suspend fun getGenres(): ApiResult<List<GenreDto>> = safeApiCall { novelApi.getGenres() }
}
