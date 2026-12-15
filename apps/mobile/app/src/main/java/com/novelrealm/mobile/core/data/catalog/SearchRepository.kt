package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.network.ApiResult

class SearchRepository(private val catalogue: NovelRepository) {
    suspend fun novels(filter: NovelFilter, page: Int): ApiResult<PageResponseNovelResponse> =
        catalogue.getNovels(page, filter)
}
