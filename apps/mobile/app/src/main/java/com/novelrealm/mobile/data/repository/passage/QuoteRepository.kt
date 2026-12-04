package com.novelrealm.mobile.data.repository.passage

import com.novelrealm.mobile.data.remote.api.passage.QuoteApi
import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.CreateQuoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.NovelQuoteCountDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteAnchorDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteFiltersDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.safeApiCall

class QuoteRepository(private val quoteApi: QuoteApi) {

    suspend fun create(chapterId: Long, blockIndex: Int, startOffset: Int, endOffset: Int): ApiResult<QuoteDto> =
        safeApiCall { quoteApi.create(chapterId, CreateQuoteRequestDto(blockIndex, startOffset, endOffset)) }

    suspend fun list(filters: QuoteFiltersDto, page: Int): ApiResult<PageDto<QuoteDto>> =
        safeApiCall { quoteApi.list(filters.toQueryMap(), page = page) }

    suspend fun counts(): ApiResult<List<NovelQuoteCountDto>> = safeApiCall { quoteApi.counts() }

    suspend fun anchor(quoteId: Long): ApiResult<QuoteAnchorDto> = safeApiCall { quoteApi.anchor(quoteId) }

    suspend fun delete(quoteId: Long): ApiResult<Unit> = safeApiCall { quoteApi.delete(quoteId) }
}
