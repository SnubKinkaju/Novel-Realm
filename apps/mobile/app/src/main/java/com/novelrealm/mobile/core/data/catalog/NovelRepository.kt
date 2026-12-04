package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.GenreApi
import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 20

class NovelRepository(private val novelApi: NovelApi, private val genreApi: GenreApi) {

    suspend fun getNovels(page: Int, filter: NovelFilter): ApiResult<PageResponseNovelResponse> = safeApiCall {
        novelApi.search(
            q = filter.query?.takeIf { it.isNotBlank() },
            genreId = filter.genreId,
            status = filter.status,
            sort = filter.sort,
            page = page,
            size = PAGE_SIZE,
        )
    }

    suspend fun getNovelDetail(id: Long): ApiResult<NovelDetailResponse> = safeApiCall { novelApi.findById(id) }

    suspend fun getGenres(): ApiResult<List<GenreResponse>> = safeApiCall { genreApi.findAll() }
}
