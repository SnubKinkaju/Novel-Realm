package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelSortDirection
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.data.source.sheet.NovelSite
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val PAGE_SIZE = 20

/** As many as the chapter lists [ChapterRepository] keeps, so that a page opened again finds both. */
private const val REMEMBERED_DETAILS = 4

/**
 * The detail of a downloaded novel comes from the device when the server cannot be reached. The last details fetched
 * stay in memory, for a page opened again to show at once, and the reader and the text of its chapter, which both ask
 * for the detail as the reader opens, share one request.
 */
class NovelRepository(
    private val novelApi: NovelApi,
    private val offline: OfflineShelf = OfflineShelf.Empty,
    private val sites: suspend (NovelDetailResponse) -> NovelSite? = { null },
) {

    private val details = RecentEntries<Long, NovelDetailResponse>(REMEMBERED_DETAILS)

    /** The details being fetched for [cardBook], by novel, which a second caller awaits. */
    private val bookLoads = mutableMapOf<Long, CompletableDeferred<NovelDetailResponse?>>()

    suspend fun cardBook(id: Long): NovelDetailResponse? = details[id] ?: loadBook(id)

    private suspend fun loadBook(id: Long): NovelDetailResponse? {
        val mine = CompletableDeferred<NovelDetailResponse?>()
        val running = synchronized(bookLoads) { bookLoads.putIfAbsent(id, mine) }

        if (running != null) return awaitBook(id, running)

        return try {
            getNovelDetail(id).dataOrNull().also(mine::complete)
        } finally {
            synchronized(bookLoads) { bookLoads.remove(id, mine) }
            mine.cancel()
        }
    }

    // The fetch of another caller that was cancelled is done again for this one.
    private suspend fun awaitBook(id: Long, running: CompletableDeferred<NovelDetailResponse?>) = try {
        running.await()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
        cardBook(id)
    }

    /** The detail as it was last fetched in this session, or null when it was not. */
    fun cachedDetail(id: Long): NovelDetailResponse? = details[id]

    /** The site of [novel] as its page names it, with its source when the member added its extension. */
    suspend fun siteOf(novel: NovelDetailResponse): NovelSite? = sites(novel)

    suspend fun getNovels(page: Int, filter: NovelFilter): ApiResult<PageResponseNovelResponse> = safeApiCall {
        novelApi.search(
            q = filter.query?.takeIf { it.isNotBlank() },
            genreIds = filter.genres.sorted().ifEmpty { null },
            excludedGenreIds = filter.excludedGenres.sorted().ifEmpty { null },
            status = filter.status,
            sort = filter.sort,
            direction = filter.ascending?.let { if (it) NovelSortDirection.ASC else NovelSortDirection.DESC },
            page = page,
            size = PAGE_SIZE,
        )
    }

    suspend fun getNovelDetail(id: Long): ApiResult<NovelDetailResponse> {
        val result = safeApiCall { novelApi.findById(id).also { details.put(id, it) } }
        val unreachable = (result as? ApiResult.Error)?.isConnectionFailure == true
        val downloaded = if (unreachable) offline.novel(id) else null

        return downloaded?.let { ApiResult.Success(it) } ?: result
    }
}
