package com.novelrealm.mobile.core.data.passage

import com.novelrealm.client.api.QuoteApi
import com.novelrealm.client.model.CreateQuoteRequest
import com.novelrealm.client.model.NovelQuoteCountResponse
import com.novelrealm.client.model.PageResponseQuoteResponse
import com.novelrealm.client.model.QuoteAnchorResponse
import com.novelrealm.client.model.QuoteResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 20

class QuoteRepository(private val quoteApi: QuoteApi) {

    suspend fun create(chapterId: Long, blockIndex: Int, startOffset: Int, endOffset: Int): ApiResult<QuoteResponse> =
        safeApiCall {
            quoteApi.create(
                chapterId,
                CreateQuoteRequest(blockIndex = blockIndex, endOffset = endOffset, startOffset = startOffset),
            )
        }

    /**
     * The collection, filtered and sorted by the server: the list is paged, so a filter or a sort applied by the app
     * would only reach the pages already loaded.
     */
    suspend fun list(filter: QuoteFilter, page: Int): ApiResult<PageResponseQuoteResponse> = safeApiCall {
        quoteApi.list(
            novelId = filter.novelId,
            q = filter.query?.takeIf { it.isNotBlank() },
            sort = filter.sort,
            days = filter.days,
            page = page,
            size = PAGE_SIZE,
        )
    }

    suspend fun counts(): ApiResult<List<NovelQuoteCountResponse>> = safeApiCall { quoteApi.counts() }

    /** The only call that makes the server read a whole chapter: it is made only when the reader goes to the quote. */
    suspend fun anchor(quoteId: Long): ApiResult<QuoteAnchorResponse> = safeApiCall { quoteApi.anchor(quoteId) }

    suspend fun delete(quoteId: Long): ApiResult<Unit> = safeApiCall { quoteApi.delete(quoteId) }
}

val PageResponseQuoteResponse.isLastPage: Boolean
    get() = page >= totalPages - 1
