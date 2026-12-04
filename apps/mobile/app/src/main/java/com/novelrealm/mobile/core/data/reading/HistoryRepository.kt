package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 20

class HistoryRepository(private val historyApi: HistoryApi) {

    suspend fun getHistory(page: Int): ApiResult<PageResponseHistoryEntryResponse> =
        safeApiCall { historyApi.list(page = page, size = PAGE_SIZE) }

    suspend fun clearAll(): ApiResult<Unit> = safeApiCall { historyApi.clearAll() }

    suspend fun clearNovel(novelId: Long): ApiResult<Unit> = safeApiCall { historyApi.clearNovel(novelId) }
}
