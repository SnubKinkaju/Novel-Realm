package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.model.PageResponseHistoryEntryResponse

/**
 * A [HistoryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers an empty last page; a call without a page asks for the first, as on the server.
 */
class FakeHistoryApi : HistoryApi {

    var onList: suspend (page: Int) -> PageResponseHistoryEntryResponse = { historyPage(emptyList()) }
    var onClearAll: suspend () -> Unit = {}
    var onClearNovel: suspend (Long) -> Unit = {}

    override suspend fun list(novelId: Long?, sort: String?, page: Int?, size: Int?): PageResponseHistoryEntryResponse =
        onList(page ?: 0)

    override suspend fun clearAll() = onClearAll()

    override suspend fun clearNovel(novelId: Long) = onClearNovel(novelId)
}
