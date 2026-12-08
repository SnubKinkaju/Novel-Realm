package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.model.BatchMarkChaptersReadRequest
import com.novelrealm.client.model.ChapterProgressResponse
import com.novelrealm.client.model.MarkChapterReadRequest
import com.novelrealm.client.model.NovelProgressSummaryResponse
import com.novelrealm.client.model.SaveChapterPositionRequest
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.data.textposition.TextPositionStore
import com.novelrealm.mobile.core.data.offline.PendingProgress
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.WriteFate
import com.novelrealm.mobile.core.network.safeApiCall
import com.novelrealm.mobile.core.network.writeFate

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
 * The progress of the reader reaches the server even when the network or the server fails: an opening, a finish or a
 * position that the server did not take for now, by [writeFate], waits in [pending], and [sendPending] delivers it
 * later. [onRead]
 * hears the chapters the reader finished or the user marked read, for the downloads to delete, and [changes] every
 * reading sent, for the history to know it is old. [textPositions] tells the positions this device saved as a share
 * of the text from those that count the pixels of a page.
 */
class ProgressRepository(
    private val chapterProgressApi: ChapterProgressApi,
    private val pending: PendingProgressStore? = null,
    private val onRead: (List<Long>) -> Unit = {},
    private val changes: HistoryChanges = HistoryChanges(),
    val textPositions: TextPositionStore = TextPositionStore(),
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

    suspend fun open(chapterId: Long): ApiResult<Unit> {
        val owner = pending?.account

        return keptOffline(changes.recorded { chapterProgressApi.callOpen(chapterId) }) { it.opened(chapterId, owner) }
    }

    suspend fun finish(chapterId: Long): ApiResult<Unit> {
        val owner = pending?.account
        val result = keptOffline(changes.recorded { chapterProgressApi.finish(chapterId) }) {
            it.finished(chapterId, owner)
        }

        if (result is ApiResult.Success) onRead(listOf(chapterId))

        return result
    }

    suspend fun savePosition(chapterId: Long, percent: Int): ApiResult<ChapterProgressResponse> {
        val owner = pending?.account
        val request = SaveChapterPositionRequest(percent)
        val result = changes.recorded { chapterProgressApi.savePosition(chapterId, request) }

        when (result.writeFate) {
            WriteFate.Delivered -> pending?.positionSent(chapterId, owner)
            WriteFate.Later -> pending?.positioned(chapterId, percent, owner)
            WriteFate.Refused -> Unit
        }

        return result
    }

    /**
     * Sends what waits for the account signed in, the openings first, as the reader made them: false when the network
     * or the server failed again or the session ended, to try later. An entry the server refuses for good, a chapter
     * gone say, is dropped rather than retried forever. Signed out, nothing is sent: the list waits for its account.
     */
    suspend fun sendPending(): Boolean = pending?.let { chapterProgressApi.sendAll(it, changes) } ?: true

    /**
     * A progress the server did not take for now waits for its account: a 401 is an expired token, whose account signs
     * in again.
     */
    private fun keptOffline(result: ApiResult<Unit>, keep: (PendingProgressStore) -> Unit): ApiResult<Unit> {
        val store = pending

        if (store == null || result.writeFate != WriteFate.Later) return result

        keep(store)

        return ApiResult.Success(Unit)
    }
}

/** A call that sends the progress, which [HistoryChanges] hears of. */
private suspend fun <T> HistoryChanges.recorded(block: suspend () -> T): ApiResult<T> =
    safeApiCall(block).also { changed() }

/** The passes over what waits for the account signed in when they start, which a change of account stops. */
private suspend fun ChapterProgressApi.sendAll(store: PendingProgressStore, changes: HistoryChanges): Boolean {
    val owner = store.account ?: return true
    var passes = 0
    var delivered = true

    while (delivered && store.waitsFor(owner) && passes++ < MAX_PASSES) delivered = sendOnce(store, owner, changes)

    return delivered
}

private fun PendingProgressStore.waitsFor(owner: AccountKey) = account == owner && pending.value.isNotEmpty()

/**
 * One pass over what waits in [store] for [owner], the openings first: false when the network or the server failed
 * for now, or the session ended, which a 401 does with an expired token; nothing is sent once another account holds
 * [store]. An entry the server refuses for good is dropped.
 */
private suspend fun ChapterProgressApi.sendOnce(
    store: PendingProgressStore,
    owner: AccountKey,
    changes: HistoryChanges,
): Boolean {
    for (entry in store.pending.value.sortedByDescending { it.opened }) {
        val result = if (store.account == owner) send(entry, changes) else null

        if (result == null || result.writeFate == WriteFate.Later) return false

        store.delivered(entry, owner)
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

private fun ChapterProgressResponse.toProgress(): ChapterProgress =
    ChapterProgress(chapterId = chapterId, read = read, scrollPosition = scrollPosition)
