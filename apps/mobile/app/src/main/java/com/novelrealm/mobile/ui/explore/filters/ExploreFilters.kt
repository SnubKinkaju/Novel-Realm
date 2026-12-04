package com.novelrealm.mobile.ui.explore.filters

import com.novelrealm.mobile.data.remote.dto.catalog.NovelFiltersDto

/** The order of the catalogue; [id] is the `sort` parameter of `GET /api/novels`. */
enum class ExploreSort(val id: String, val label: String) {
    RECENT("recent", "Récents"),
    POPULARITY("popularity", "Les plus suivis"),
    RATING("rating", "Mieux notés"),
    TITLE("title", "Titre A-Z");

    companion object {
        val DEFAULT = RECENT
    }
}

/** [id] is the `status` parameter of `GET /api/novels`, left out to list every novel. */
enum class ExploreStatus(val id: String?, val label: String) {
    ALL(null, "Tous"),
    ONGOING("ONGOING", "En cours"),
    COMPLETED("COMPLETED", "Terminés"),
}

data class ExploreFilters(
    val query: String = "",
    val genreId: Long? = null,
    val sort: ExploreSort = ExploreSort.DEFAULT,
    val status: ExploreStatus = ExploreStatus.ALL,
) {

    val isActive: Boolean
        get() = query.isNotBlank() || genreId != null || status != ExploreStatus.ALL || sort != ExploreSort.DEFAULT

    fun withGenreToggled(genreId: Long?): ExploreFilters =
        copy(genreId = if (this.genreId == genreId) null else genreId)

    fun toRequest(): NovelFiltersDto =
        NovelFiltersDto(query = query, genreId = genreId, status = status.id, sort = sort.id)
}

data class FilterActions(
    val onQueryChange: (String) -> Unit,
    val onGenreSelect: (Long?) -> Unit,
    val onSortSelect: (ExploreSort) -> Unit,
    val onStatusSelect: (ExploreStatus) -> Unit,
    val onClear: () -> Unit,
)
