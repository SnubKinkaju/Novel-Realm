package com.novelrealm.mobile.feature.novel.filter

import com.novelrealm.client.model.ChapterDirection
import com.novelrealm.client.model.ChapterDisplay
import com.novelrealm.client.model.ChapterListViewResponse
import com.novelrealm.client.model.ChapterReadFilter
import com.novelrealm.client.model.ChapterSort
import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.detail.after

internal val InheritedView = ChapterViewRequest(null, null, null, null, null)

internal fun NovelDetailUiState.showView(view: ChapterListViewResponse): NovelDetailUiState {
    val settings = view.effective
    val next = settings.asFilter(filter.query)

    return after(NovelDetailAction.ChangeFilter(next)).copy(
        savedView = view, ascending = settings.sortDirection != ChapterDirection.DESC,
    )
}

internal fun ChapterViewRequest.inheriting(parent: ChapterViewRequest) = ChapterViewRequest(
    bookmarkedOnly = bookmarkedOnly ?: parent.bookmarkedOnly ?: false,
    displayMode = displayMode ?: parent.displayMode ?: ChapterDisplay.TITLE_AND_NUMBER,
    readFilter = readFilter ?: parent.readFilter ?: ChapterReadFilter.ALL,
    sortBy = sortBy ?: parent.sortBy ?: ChapterSort.NUMBER,
    sortDirection = sortDirection ?: parent.sortDirection ?: ChapterDirection.ASC,
)

private fun ChapterViewRequest.asFilter(query: String): ChapterListFilter {
    val read = when (readFilter) {
        ChapterReadFilter.IN_PROGRESS -> ReadFilter.STARTED
        ChapterReadFilter.READ -> ReadFilter.READ
        ChapterReadFilter.UNREAD -> ReadFilter.UNREAD
        else -> ReadFilter.ALL
    }

    return ChapterListFilter(
        query = query,
        read = read,
        bookmarkedOnly = bookmarkedOnly == true,
        sortBy = sortBy ?: ChapterSort.NUMBER,
        numberOnly = displayMode == ChapterDisplay.NUMBER_ONLY,
    )
}

internal fun NovelDetailUiState.viewRequest(next: ChapterListFilter): ChapterViewRequest {
    val base = savedView?.overrides ?: InheritedView

    return base.withChanges(filter, next)
}

private fun ChapterViewRequest.withChanges(filter: ChapterListFilter, next: ChapterListFilter): ChapterViewRequest {
    val read = when (next.read) {
        ReadFilter.ALL -> ChapterReadFilter.ALL
        ReadFilter.UNREAD -> ChapterReadFilter.UNREAD
        ReadFilter.STARTED -> ChapterReadFilter.IN_PROGRESS
        ReadFilter.READ -> ChapterReadFilter.READ
    }

    return copy(
        readFilter = if (next.read == filter.read) readFilter else read,
        bookmarkedOnly = if (next.bookmarkedOnly == filter.bookmarkedOnly) bookmarkedOnly else next.bookmarkedOnly,
        sortBy = if (next.sortBy == filter.sortBy) sortBy else next.sortBy,
        displayMode = when {
            next.numberOnly == filter.numberOnly -> displayMode
            next.numberOnly -> ChapterDisplay.NUMBER_ONLY
            else -> ChapterDisplay.TITLE_AND_NUMBER
        },
    )
}
