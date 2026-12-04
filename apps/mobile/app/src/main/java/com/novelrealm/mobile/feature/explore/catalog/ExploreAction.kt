package com.novelrealm.mobile.feature.explore.catalog

import com.novelrealm.mobile.feature.explore.filters.ExploreSort
import com.novelrealm.mobile.feature.explore.filters.ExploreStatus

sealed interface ExploreAction {

    data class ChangeQuery(val query: String) : ExploreAction

    data class SelectGenre(val genreId: Long?) : ExploreAction

    data class SelectSort(val sort: ExploreSort) : ExploreAction

    data class SelectStatus(val status: ExploreStatus) : ExploreAction

    data object ClearFilters : ExploreAction

    data object LoadMore : ExploreAction

    data object Retry : ExploreAction

    data class ToggleLibrary(val novelId: Long) : ExploreAction

    data class OpenNovel(val novelId: Long) : ExploreAction

    /** The tab came on screen, the first time or back from a novel's page, whose heart may have changed. */
    data object TabShown : ExploreAction
}
