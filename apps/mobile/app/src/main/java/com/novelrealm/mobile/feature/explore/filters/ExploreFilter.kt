package com.novelrealm.mobile.feature.explore.filters

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.catalog.NovelFilter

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

/** [status] is the `status` parameter of `GET /api/novels`, left out to list every novel. */
enum class ExploreStatus(val status: NovelStatus?, val label: String) {
    ALL(null, "Tous"),
    ONGOING(NovelStatus.ONGOING, "En cours"),
    COMPLETED(NovelStatus.COMPLETED, "Terminés"),
}

/** What the reader narrowed the catalogue to: a search, a genre, an order and a status. */
data class ExploreFilter(
    val query: String = "",
    val genreId: Long? = null,
    val sort: ExploreSort = ExploreSort.DEFAULT,
    val status: ExploreStatus = ExploreStatus.ALL,
) {

    val isActive: Boolean
        get() = query.isNotBlank() || genreId != null || status != ExploreStatus.ALL || sort != ExploreSort.DEFAULT

    fun withGenreToggled(genreId: Long?): ExploreFilter =
        copy(genreId = if (this.genreId == genreId) null else genreId)

    fun toRequest(): NovelFilter = NovelFilter(query = query, genreId = genreId, status = status.status, sort = sort.id)
}
