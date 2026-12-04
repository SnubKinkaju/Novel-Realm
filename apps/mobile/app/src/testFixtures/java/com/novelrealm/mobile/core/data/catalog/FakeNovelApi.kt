package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelStatus
import com.novelrealm.client.model.PageResponseNovelResponse

/**
 * A [NovelApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer. [onSearch] receives the parameters
 * of the search as the [NovelFilter] they were sent from, and the page.
 */
class FakeNovelApi : NovelApi {

    var onSearch: suspend (NovelFilter, Int) -> PageResponseNovelResponse = { _, _ -> novelPage() }
    var onFindById: suspend (Long) -> NovelDetailResponse = { throw UnsupportedOperationException() }

    override suspend fun findById(id: Long): NovelDetailResponse = onFindById(id)

    override suspend fun search(
        q: String?,
        genreId: Long?,
        status: NovelStatus?,
        sort: String?,
        page: Int?,
        size: Int?,
    ): PageResponseNovelResponse =
        onSearch(NovelFilter(query = q, genreId = genreId, status = status, sort = sort), page ?: 0)
}
