package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.client.api.GenreApi
import com.novelrealm.client.api.NovelApi
import com.novelrealm.client.model.GenreResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelSortDirection
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.core.data.offline.OfflineShelf
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.network.safeApiCall

private const val PAGE_SIZE = 20

/** As many as the chapter lists [ChapterRepository] keeps, so that a page opened again finds both. */
private const val REMEMBERED_DETAILS = 4

/**
 * The detail of a downloaded novel comes from the device when the server cannot be reached. The last details fetched
 * stay in memory, for a page opened again to show at once.
 */
class NovelRepository(
    private val novelApi: NovelApi,
    private val genreApi: GenreApi,
    private val offline: OfflineShelf = OfflineShelf.Empty,
) {

    private val details = RecentEntries<Long, NovelDetailResponse>(REMEMBERED_DETAILS)

    suspend fun cardBook(id: Long): NovelDetailResponse? = details[id] ?: getNovelDetail(id).dataOrNull()

    /** The detail as it was last fetched in this session, or null when it was not. */
    fun cachedDetail(id: Long): NovelDetailResponse? = details[id]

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

    suspend fun getGenres(): ApiResult<List<GenreResponse>> = safeApiCall { genreApi.findAll() }
}
