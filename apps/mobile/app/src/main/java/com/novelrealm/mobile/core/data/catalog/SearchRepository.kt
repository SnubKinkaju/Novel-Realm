package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.MemberFollowApi
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

class SearchRepository(private val catalogue: NovelRepository, private val members: MemberFollowApi) {
    suspend fun readers(query: String) = safeApiCall { members.search(query, null) }

    suspend fun getGenres() = catalogue.getGenres()

    suspend fun novels(filter: NovelFilter, page: Int): ApiResult<PageResponseNovelResponse> =
        catalogue.getNovels(page, filter)
}
