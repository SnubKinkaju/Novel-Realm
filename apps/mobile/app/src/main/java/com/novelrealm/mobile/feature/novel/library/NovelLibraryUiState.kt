package com.novelrealm.mobile.feature.novel.library

import com.novelrealm.client.model.CategoryDetailResponse
import com.novelrealm.mobile.feature.novel.header.NovelActionSummary

data class NovelLibraryUiState(
    val novelId: Long,
    val status: String? = null,
    val categories: List<CategoryDetailResponse> = emptyList(),
) {
    val inLibrary: Boolean get() = status != null

    /** The shelves that hold the novel on the server. */
    val shelvedIds: Set<Long>
        get() = categories.filter { it.holds(novelId) }.map { it.id }.toSet()

    fun actionSummary(reviewCount: Long): NovelActionSummary =
        NovelActionSummary(inLibrary = inLibrary, shelvesCount = shelvedIds.size, reviewCount = reviewCount)
}

internal fun CategoryDetailResponse.holds(novelId: Long): Boolean = novels.any { it.id == novelId }

internal fun NovelLibraryUiState.withShelf(shelf: CategoryDetailResponse): NovelLibraryUiState =
    copy(categories = categories + shelf)
