package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.NovelReadingApi
import com.novelrealm.client.model.ChapterMarksRequest
import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/** [onRead] hears the chapters the user marked read, for the downloads to delete; a read mark changes the history. */
class NovelReadingRepository(
    private val api: NovelReadingApi,
    private val onRead: (List<Long>) -> Unit = {},
    private val changes: HistoryChanges = HistoryChanges(),
) {

    suspend fun resume(novelId: Long) = safeApiCall { api.resume(novelId) }

    suspend fun view(novelId: Long) = safeApiCall { api.chapterList(novelId) }

    suspend fun saveView(novelId: Long, account: Boolean, view: ChapterViewRequest) = safeApiCall {
        if (account) api.setAccountView(view) else api.setNovelView(novelId, view)
    }

    suspend fun mark(novelId: Long, ids: List<Long>, enabled: Boolean, bookmark: Boolean) = safeApiCall {
        val states = chapterMarks(ids, enabled)

        if (bookmark) api.setBookmarks(novelId, states) else api.setReadMarks(novelId, states)
    }.also {
        if (!bookmark && it is ApiResult.Success) readMarked(ids, enabled)
    }

    private fun readMarked(ids: List<Long>, enabled: Boolean) {
        changes.changed()

        if (enabled) onRead(ids)
    }
}

private fun chapterMarks(ids: List<Long>, enabled: Boolean) = ChapterMarksRequest(
    enabledIds = if (enabled) ids else emptyList(),
    disabledIds = if (enabled) emptyList() else ids,
)
