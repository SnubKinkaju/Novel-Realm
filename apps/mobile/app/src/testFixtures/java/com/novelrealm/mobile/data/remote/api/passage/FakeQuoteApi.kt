package com.novelrealm.mobile.data.remote.api.passage

import com.novelrealm.mobile.data.remote.dto.paging.PageDto
import com.novelrealm.mobile.data.remote.dto.passage.CreateQuoteRequestDto
import com.novelrealm.mobile.data.remote.dto.passage.NovelQuoteCountDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteAnchorDto
import com.novelrealm.mobile.data.remote.dto.passage.QuoteDto

/**
 * A [QuoteApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeQuoteApi : QuoteApi {

    var onCreate: suspend (Long, CreateQuoteRequestDto) -> QuoteDto = { _, _ -> throw UnsupportedOperationException() }
    var onList: suspend (Map<String, String>, Int) -> PageDto<QuoteDto> = { _, _ -> PageDto() }
    var onCounts: suspend () -> List<NovelQuoteCountDto> = { emptyList() }
    var onAnchor: suspend (Long) -> QuoteAnchorDto = { throw UnsupportedOperationException() }
    var onDelete: suspend (Long) -> Unit = {}

    override suspend fun create(chapterId: Long, body: CreateQuoteRequestDto): QuoteDto = onCreate(chapterId, body)

    override suspend fun list(filters: Map<String, String>, page: Int, size: Int): PageDto<QuoteDto> =
        onList(filters, page)

    override suspend fun counts(): List<NovelQuoteCountDto> = onCounts()

    override suspend fun anchor(quoteId: Long): QuoteAnchorDto = onAnchor(quoteId)

    override suspend fun delete(quoteId: Long) = onDelete(quoteId)
}
