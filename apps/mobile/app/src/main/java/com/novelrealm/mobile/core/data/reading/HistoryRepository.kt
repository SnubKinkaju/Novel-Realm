package com.novelrealm.mobile.core.data.reading

import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 20

/**
 * The history as Mihon shows it: a page holds the latest reading of [PAGE_SIZE] novels, so one request fills the
 * screen however many chapters each novel counts.
 */
class HistoryRepository(private val historyApi: HistoryApi) {

    suspend fun getHistory(page: Int): ApiResult<PageResponseHistoryEntryResponse> =
        safeApiCall { historyApi.list(page = page, size = PAGE_SIZE, latest = true) }

    /** Refresh the entire loaded range to preserve the scroll anchor when returning to a later day. */
    internal suspend fun getHistory(numbers: IntRange): ApiResult<PageResponseHistoryEntryResponse> {
        var number = numbers.first
        var result = getHistory(number)
        val entries = mutableListOf<HistoryEntryResponse>()

        while (result is ApiResult.Success) {
            val page = result.data
            entries += page.content

            if (number == numbers.last || number + 1 >= page.totalPages) {
                return ApiResult.Success(page.copy(content = entries))
            }

            number++
            result = getHistory(number)
        }

        return result
    }

    /**
     * Mihon shows a novel's previous reading once its latest is removed: for each novel whose readings in [entries] are
     * all [hidden], its readings down to the first one shown. A novel the server cannot answer for stays hidden.
     */
    suspend fun earlierReadings(entries: List<HistoryEntryResponse>,
        hidden: Map<Long, String>): List<HistoryEntryResponse> {
        fun shown(entry: HistoryEntryResponse) = hidden[entry.chapterId] != entry.readAt

        val covered = entries.groupBy { it.novelId }.filterValues { readings -> readings.none(::shown) }.keys

        return covered.flatMap { novelId ->
            val readings = safeApiCall { historyApi.list(novelId = novelId, size = PAGE_SIZE) }.dataOrNull()?.content

            readings.orEmpty().let { all -> all.take(all.indexOfFirst(::shown) + 1) }
        }
    }

    suspend fun clearAll(): ApiResult<Unit> = safeApiCall { historyApi.clearAll() }

    suspend fun clearNovel(novelId: Long): ApiResult<Unit> = safeApiCall { historyApi.clearNovel(novelId) }
}
