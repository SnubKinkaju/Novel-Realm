package com.novelrealm.mobile.data.repository.library

import com.novelrealm.mobile.data.remote.api.library.HistoryApi
import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class HistoryRepository(private val historyApi: HistoryApi) {

    suspend fun getHistory(page: Int): ApiResult<PageDto<HistoryEntryDto>> =
        safeApiCall { historyApi.getHistory(page = page) }

    suspend fun clearAll(): ApiResult<Unit> = safeApiCall { historyApi.clearAll() }

    suspend fun clearNovel(novelId: Long): ApiResult<Unit> = safeApiCall { historyApi.clearNovel(novelId) }
}
