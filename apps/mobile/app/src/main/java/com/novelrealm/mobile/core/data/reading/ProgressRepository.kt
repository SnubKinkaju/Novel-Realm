package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.MarkChapterReadRequest
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.SaveChapterPositionRequest
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.data.offline.PendingProgress
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR

/** What the reader keeps adding while a send runs goes in the next pass, a few at most. */
private const val MAX_PASSES = 3

/**
 * The reading progress of a chapter as the screens keep it: they record a read mark or a position at once, before the
 * server answers, so this has no time of reading. [scrollPosition] is a percentage from 0 to 100.
 */
data class ChapterProgress(
    val chapterId: Long,
    val read: Boolean = false,
    val scrollPosition: Int = 0,
)

/**
 * The progress of the reader reaches the server even when the network is gone: an opening, a finish or a position that
 * fails for want of a connection waits in [pending], and [sendPending] delivers it once the network is back. [onRead]
 * hears the chapters the reader finished or the user marked read, for the downloads to delete, and [changes] every
 * reading sent, for the history to know it is old.
 */
class ProgressRepository(
    private val chapterProgressApi: ChapterProgressApi,
    private val pending: PendingProgressStore? = null,
    private val onRead: (List<Long>) -> Unit = {},
    private val changes: HistoryChanges = HistoryChanges(),
) {

    suspend fun getNovelProgress(novelId: Long): ApiResult<List<ChapterProgress>> =
        safeApiCall { chapterProgressApi.novelProgress(novelId).map { it.toProgress() } }

    suspend fun getSummary(): ApiResult<List<NovelProgressSummaryResponse>> =
        safeApiCall { chapterProgressApi.summary() }

    suspend fun markRead(chapterId: Long, read: Boolean): ApiResult<ChapterProgressResponse> =
        changes.recorded { chapterProgressApi.setRead(chapterId, MarkChapterReadRequest(read)) }
            .also { if (read && it is ApiResult.Success) onRead(listOf(chapterId)) }

    suspend fun markBatch(chapterIds: List<Long>, read: Boolean): ApiResult<List<ChapterProgressResponse>> =
        changes.recorded { chapterProgressApi.setReadBatch(BatchMarkChaptersReadRequest(chapterIds, read)) }
            .also { if (read && it is ApiResult.Success) onRead(chapterIds) }

    suspend fun open(chapterId: Long): ApiResult<Unit> =
        keptOffline(changes.recorded { chapterProgressApi.callOpen(chapterId) }) { it.opened(chapterId) }

    suspend fun finish(chapterId: Long): ApiResult<Unit> {
        val result = keptOffline(changes.recorded { chapterProgressApi.finish(chapterId) }) { it.finished(chapterId) }

        if (result is ApiResult.Success) onRead(listOf(chapterId))

        return result
    }

    suspend fun savePosition(chapterId: Long, percent: Int): ApiResult<ChapterProgressResponse> {
        val request = SaveChapterPositionRequest(percent)
        val result = changes.recorded { chapterProgressApi.savePosition(chapterId, request) }

        when {
            result is ApiResult.Success -> pending?.positionSent(chapterId)
            result.unreached() -> pending?.positioned(chapterId, percent)
        }

        return result
    }

    /**
     * Sends what waits, the openings first, as the reader made them: false when the network failed again, to try
     * later. An entry the server refuses for good, a chapter gone say, is dropped rather than retried forever.
     */
    suspend fun sendPending(): Boolean {
        val store = pending ?: return true
        var passes = 0
        var delivered = true

        while (delivered && store.pending.value.isNotEmpty() && passes++ < MAX_PASSES) {
            delivered = chapterProgressApi.sendOnce(store, changes)
        }

        return delivered
    }

    private fun keptOffline(result: ApiResult<Unit>, keep: (PendingProgressStore) -> Unit): ApiResult<Unit> {
        val store = pending

        if (store == null || !result.unreached()) return result

        keep(store)

        return ApiResult.Success(Unit)
    }
}

/** A call that sends the progress, which [HistoryChanges] hears of. */
private suspend fun <T> HistoryChanges.recorded(block: suspend () -> T): ApiResult<T> =
    safeApiCall(block).also { changed() }

/** One pass over what waits in [store], the openings first: false when the network or the server failed. */
private suspend fun ChapterProgressApi.sendOnce(store: PendingProgressStore, changes: HistoryChanges): Boolean {
    for (entry in store.pending.value.sortedByDescending { it.opened }) {
        val result = send(entry, changes)

        if (result.unreached() || result.isServerFailure()) return false

        store.delivered(entry)
    }

    return true
}

private suspend fun ChapterProgressApi.send(entry: PendingProgress, changes: HistoryChanges): ApiResult<Unit> {
    val opened = if (entry.opened) changes.recorded { callOpen(entry.chapterId) } else null
    val finished = if (entry.finished) changes.recorded { finish(entry.chapterId) } else null
    val position = entry.percent?.let { percent ->
        changes.recorded { savePosition(entry.chapterId, SaveChapterPositionRequest(percent)) }
    }

    return listOfNotNull(opened, finished, position).filterIsInstance<ApiResult.Error>().firstOrNull()
        ?: ApiResult.Success(Unit)
}

private fun ApiResult<*>.unreached(): Boolean = (this as? ApiResult.Error)?.isConnectionFailure == true

private fun ApiResult<*>.isServerFailure(): Boolean = this is ApiResult.Error && (code ?: 0) >= HTTP_INTERNAL_ERROR

private fun ChapterProgressResponse.toProgress(): ChapterProgress =
    ChapterProgress(chapterId = chapterId, read = read, scrollPosition = scrollPosition)
