package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.MemberFollowApi
import com.novelrealm.client.model.CursorPageResponseMemberSummaryResponse
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.testing.unusedApi

class CatalogSearchFixture {
    var catalogue: suspend (filter: NovelFilter, page: Int) -> PageResponseNovelResponse =
        { _, _ -> novelPage() }
    val novelRequests = mutableListOf<NovelFilter>()

    private val novelApi = FakeNovelApi().apply {
        onSearch = { filter, page ->
            novelRequests += filter
            catalogue(filter, page)
        }
    }

    val genreApi = FakeGenreApi()

    val memberQueries = mutableListOf<String>()

    fun repository(): SearchRepository {
        val books = NovelRepository(novelApi, genreApi)
        val readers = object : MemberFollowApi by unusedApi() {
            override suspend fun search(q: String, cursor: String?, limit: Int?):
                CursorPageResponseMemberSummaryResponse {
                memberQueries += q

                return CursorPageResponseMemberSummaryResponse(emptyList(), null)
            }
        }

        return SearchRepository(books, readers)
    }
}
