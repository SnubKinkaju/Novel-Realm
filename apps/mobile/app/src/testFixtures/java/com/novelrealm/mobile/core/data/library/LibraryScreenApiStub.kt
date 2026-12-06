package com.novelrealm.mobile.core.data.library

import com.novelrealm.client.api.LibraryBatchApi
import com.novelrealm.client.api.LibraryBrowseApi
import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.api.LibraryMarkApi
import com.novelrealm.client.api.ShelfOrderApi
import com.novelrealm.client.api.ShelfPreferenceApi
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.LibraryBatchRequest
import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.LibraryBrowseSort
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.LibraryMarkApplyRequest
import com.novelrealm.client.model.LibraryMarkPreviewResponse
import com.novelrealm.client.model.LibraryMarkSelectionRequest
import com.novelrealm.client.model.LibrarySortDirection
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.client.model.RemovalRequest
import com.novelrealm.client.model.ResumeChapter
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfOrderRequest
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.client.model.ShelfScopeType
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.client.model.ShelfVersionRequest
import com.novelrealm.mobile.core.network.ApiResult
import java.io.IOException

private const val DEFAULT_PAGE_SIZE = 30
private const val RESUME_POSITION_PERCENT = 42
private const val RESUME_CHAPTER_COUNT = 4
private const val UNREAD_CHAPTERS = 4

class LibraryScreenApiStub : LibraryBrowseApi, LibraryBatchApi, LibraryFilingApi, LibraryMarkApi,
    ShelfOrderApi, ShelfPreferenceApi {
    val shelves = listOf(ShelfRowResponse(1, 3, "Alpha", 0), ShelfRowResponse(0, 7, "Beta", 1))
    var summary = ShelfSummaryResponse(2, shelves, "order", 1, 4)
    var destination = ShelfPreferenceResponse(null, ShelfDestinationType.UNCATEGORIZED)
    var query: String? = null
    var scope: ShelfScopeType? = null
    var sort: Triple<LibraryBrowseSort?, LibrarySortDirection?, Int?>? = null
    var file: LibraryBatchRequest? = null
    var removed: RemovalRequest? = null
    val markBatches = mutableListOf<List<Long>>()
    var marked: LibraryMarkApplyRequest? = null
    var move: ShelfOrderRequest? = null
    var created: Pair<String, String>? = null
    var filedItems = emptyList<LibraryItemResponse>()
    var restored: LibraryItemResponse? = null
    var failRestoreLookup = false
    var failReorder = false
    var refuseRemoval = false
    var previewUnread = UNREAD_CHAPTERS
    var fail = false
    var failPage: Int? = null
    var pages: List<List<LibraryItemResponse>> = emptyList()

    override suspend fun items(scope: ShelfScopeType?, categoryId: Long?, q: String?, status: ReadingStatus?,
        unreadOnly: Boolean?, sort: LibraryBrowseSort?, page: Int?, size: Int?, direction: LibrarySortDirection?,
        seed: Int?): LibraryBrowseResponse {
        val index = page ?: 0

        if (fail || failPage == index) throw IOException("offline")
        query = q
        this.scope = scope
        this.sort = Triple(sort, direction, seed)

        if (pages.isNotEmpty()) {
            val novels = PageResponseLibraryItemResponse(pages.getOrNull(index).orEmpty(), index, DEFAULT_PAGE_SIZE,
                pages.sumOf { it.size.toLong() }, pages.size)
            return LibraryBrowseResponse(novels, novels.totalElements, emptyMap())
        }

        val result = PageResponseLibraryItemResponse(emptyList(), page ?: 0, size ?: DEFAULT_PAGE_SIZE, 2, 1)

        return LibraryBrowseResponse(result, 2, mapOf("PAUSED" to 2))
    }

    fun resume(novelId: Long) = ApiResult.Success(
        NovelResumeResponse(null, ResumeMode.RESUME, 0, ResumeChapter(novelId, 1, RESUME_POSITION_PERCENT),
            RESUME_CHAPTER_COUNT))

    override suspend fun get() = destination

    override suspend fun set(shelfPreferenceResponse: ShelfPreferenceResponse) =
        shelfPreferenceResponse.also { destination = it }
    override suspend fun summary() = summary

    override suspend fun reorder(shelfOrderRequest: ShelfOrderRequest): ShelfSummaryResponse {
        if (failReorder) throw IOException("offline")

        move = shelfOrderRequest

        val rows = summary.categories.associateBy { it.id }
        summary = summary.copy(categories = shelfOrderRequest.categoryIds.mapNotNull(rows::get))

        return summary
    }

    override suspend fun byName(name: String, shelfVersionRequest: ShelfVersionRequest): ShelfRowResponse {
        created = name to shelfVersionRequest.expectedShelfVersion

        val shelf = ShelfRowResponse(0, (summary.categories.maxOfOrNull { it.id } ?: 0L) + 1, name,
            summary.categories.size)
        summary = summary.copy(categories = summary.categories + shelf)

        return shelf
    }

    override suspend fun file(libraryBatchRequest: LibraryBatchRequest): List<LibraryItemResponse> {
        file = libraryBatchRequest

        return filedItems
    }

    override suspend fun remove(removalRequest: RemovalRequest) {
        if (refuseRemoval) throw IOException("offline")

        removed = removalRequest
    }

    override suspend fun preview(libraryMarkSelectionRequest: LibraryMarkSelectionRequest) =
        LibraryMarkPreviewResponse(libraryMarkSelectionRequest.novelIds.size, previewUnread, "preview")

    override suspend fun apply(libraryMarkApplyRequest: LibraryMarkApplyRequest) {
        marked = libraryMarkApplyRequest
        markBatches.add(libraryMarkApplyRequest.novelIds)
    }

    override suspend fun add(novelId: Long, filingRequest: FilingRequest) = error("Unexpected add")

    override suspend fun get(novelId: Long): LibraryItemResponse {
        if (failRestoreLookup) throw IOException("offline")

        return checkNotNull(restored?.takeIf { it.novel.id == novelId })
    }

    override suspend fun replace(novelId: Long, filingRequest: FilingRequest) = error("Unexpected replace")
}
