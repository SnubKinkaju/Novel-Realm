package com.novelrealm.mobile.core.data.library.entry

import com.novelrealm.client.api.LibraryBatchApi
import com.novelrealm.client.api.LibraryBrowseApi
import com.novelrealm.client.api.LibraryMarkApi
import com.novelrealm.client.model.LibraryBatchRequest
import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.LibraryMarkApplyRequest
import com.novelrealm.client.model.LibraryMarkSelectionRequest
import com.novelrealm.client.model.LibrarySortDirection
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.RemovalRequest
import com.novelrealm.client.model.SelectedEntryRequest
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import kotlinx.serialization.Serializable

@Serializable
data class LibraryCriteria(
    val scope: ShelfScopeType = ShelfScopeType.ALL,
    val categoryId: Long? = null,
    val query: String = "",
    val status: ReadingStatus? = null,
    val unread: Boolean = false,
    val sort: LibraryBrowseSort = LibraryBrowseSort.TITLE,
    val page: Int = 0,
    val descending: Boolean = false,
    val excludeUnread: Boolean = false,
    val seed: Int = 0,
)

class LibraryBrowseRepository(
    private val browse: LibraryBrowseApi,
    private val batch: LibraryBatchApi,
    private val marks: LibraryMarkApi,
    val resume: suspend (Long) -> ApiResult<NovelResumeResponse>,
    private val membership: LibraryMembership = LibraryMembership(account = { null }),
    private val changes: HistoryChanges = HistoryChanges(),
) {
    suspend fun items(criteria: LibraryCriteria) = safeApiCall { pageFor(criteria) }

    private suspend fun fetch(criteria: LibraryCriteria, page: Int) = with(criteria) {
        val direction = if (descending) LibrarySortDirection.DESCENDING else LibrarySortDirection.ASCENDING

        browse.items(scope, categoryId, query, status, unread, sort, page, direction = direction, seed = seed)
    }

    private suspend fun pageFor(criteria: LibraryCriteria): LibraryBrowseResponse =
        if (criteria.excludeUnread) completedNovels(criteria, fetch(criteria, 0)) else fetch(criteria, criteria.page)

    private suspend fun completedNovels(criteria: LibraryCriteria,
        first: LibraryBrowseResponse): LibraryBrowseResponse {
        val all = first.items.content.toMutableList()

        for (index in 1 until first.items.totalPages) all += fetch(criteria, index).items.content

        val rows = all.distinctBy { it.novel.id }.filter { it.totalChapters <= it.readChapters }
        val page = first.items.copy(content = rows, page = 0, totalPages = 1, totalElements = rows.size.toLong())

        return first.copy(items = page)
    }

    /**
     * A novel drawn among those of [criteria]. With [shown], the filter the device applies on its own (the
     * downloads), the draw reads every page and picks among the novels that filter keeps, as the grid shows them.
     */
    suspend fun randomNovel(criteria: LibraryCriteria, shown: ((LibraryItemResponse) -> Boolean)? = null):
        ApiResult<Long?> = safeApiCall {
        val page = pageFor(criteria.copy(page = 0)).items

        if (page.content.isEmpty()) return@safeApiCall null

        if (shown != null) {
            val rest = (1 until page.totalPages).flatMap { pageFor(criteria.copy(page = it)).items.content }

            return@safeApiCall (page.content + rest).filter(shown).randomOrNull()?.novel?.id
        }

        val offset = kotlin.random.Random.nextLong(page.totalElements)
        val firstSize = page.content.size.toLong()

        if (offset < firstSize) return@safeApiCall page.content[offset.toInt()].novel.id

        val remaining = offset - firstSize
        val next = pageFor(criteria.copy(page = 1 + (remaining / page.propertySize).toInt())).items

        next.content.getOrNull((remaining % page.propertySize).toInt())?.novel?.id
    }

    suspend fun refreshItems(criteria: LibraryCriteria): ApiResult<LibraryBrowseResponse> {
        var result = items(criteria.copy(page = 0))
        var page = 1

        while (result is ApiResult.Success && page <= criteria.page && page < result.data.items.totalPages) {
            val previous = result.data.items.content
            result = when (val next = items(criteria.copy(page = page))) {
                is ApiResult.Error -> next
                is ApiResult.Success -> {
                    val combined = next.data.items.copy(content = previous + next.data.items.content)
                    ApiResult.Success(next.data.copy(items = combined))
                }
            }

            page++
        }

        return result
    }

    suspend fun file(entries: List<SelectedEntryRequest>, present: List<Long>, absent: List<Long>) =
        safeApiCall { batch.file(LibraryBatchRequest(absent, entries, present)) }

    suspend fun remove(entries: List<SelectedEntryRequest>) = safeApiCall { batch.remove(RemovalRequest(entries)) }
        .also { if (it is ApiResult.Success) membership.removed(entries.map { entry -> entry.novelId }) }

    suspend fun preview(ids: List<Long>) = safeApiCall { marks.preview(LibraryMarkSelectionRequest(ids)) }

    suspend fun mark(ids: List<Long>, version: String) =
        safeApiCall { marks.apply(LibraryMarkApplyRequest(ids, version)) }
            .also { if (it is ApiResult.Success) changes.changed() }
}

internal inline fun <T, R> ApiResult<T>.flatMap(next: (T) -> ApiResult<R>): ApiResult<R> = when (this) {
    is ApiResult.Error -> this
    is ApiResult.Success -> next(data)
}
