package com.novelrealm.mobile.data.remote.api.library

import com.novelrealm.mobile.data.remote.dto.library.HistoryEntryDto
import com.novelrealm.mobile.data.remote.dto.paging.PageDto

/**
 * A [HistoryApi] that answers each call through its `on...` handler, which a test replaces to answer, record, fail or
 * wait. A call no test set up answers empty, or fails when it has no empty answer.
 */
class FakeHistoryApi : HistoryApi {

    var onGetHistory: suspend (page: Int) -> PageDto<HistoryEntryDto> = { PageDto() }
    var onClearAll: suspend () -> Unit = {}
    var onClearNovel: suspend (Long) -> Unit = {}

    override suspend fun getHistory(page: Int, size: Int): PageDto<HistoryEntryDto> = onGetHistory(page)

    override suspend fun clearAll() = onClearAll()

    override suspend fun clearNovel(novelId: Long) = onClearNovel(novelId)
}
