package com.novelrealm.mobile.feature.explore.catalog

import androidx.annotation.StringRes
import com.novelrealm.mobile.R

import com.novelrealm.mobile.feature.explore.filters.ExploreFilters
import com.novelrealm.mobile.feature.explore.filters.ExploreListing

sealed interface ExploreAction {
    sealed interface Filters : ExploreAction
    sealed interface Display : ExploreAction

    data class SetLayout(val layout: BrowseLayout) : Display
    data class ChangeQuery(val query: String) : ExploreAction
    data class SelectListing(val listing: ExploreListing) : Filters
    data class EditFilters(val filters: ExploreFilters) : Filters
    data class SelectTab(val tab: SearchTab) : ExploreAction
    data class OpenNovel(val novelId: Long) : ExploreAction
    data class OpenReader(val readerId: Long) : ExploreAction
    data class ToggleLibrary(val novelId: Long, val title: String) : ExploreAction
    data object ResetFilters : Filters
    data object ApplyFilters : Filters
    data object CommitQuery : ExploreAction
    data object LoadMore : ExploreAction
    data object Retry : ExploreAction
    data object OpenFilters : ExploreAction
    data object RetryGenres : ExploreAction
    data object ReadColumns : Display
    data class Search(val open: Boolean) : ExploreAction
}

enum class SearchTab(@StringRes val label: Int) {
    Novels(R.string.explore_tab_novels_label), Readers(R.string.explore_tab_readers_label),
}
