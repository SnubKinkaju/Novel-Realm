package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.model.PageResponseNovelResponse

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

    fun repository() = SearchRepository(NovelRepository(novelApi))
}
