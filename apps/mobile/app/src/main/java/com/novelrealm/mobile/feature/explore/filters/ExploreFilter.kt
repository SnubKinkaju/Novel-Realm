package com.novelrealm.mobile.feature.explore.filters

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import com.novelrealm.mobile.core.designsystem.settingsitem.FilterChoice
import kotlinx.serialization.Serializable

enum class ExploreSort(val id: String, val label: String) {
    POPULARITY("popularity", "Popularité"),
    RECENT("recent", "Date d’ajout"),
    TITLE("title", "Titre"),
    RATING("rating", "Note"),
}

/** The order of the « Filtrer » listing: picking the current sort again turns it around, as Mihon's sort filter. */
@Serializable
data class ExploreSorting(val sort: ExploreSort = ExploreSort.POPULARITY, val ascending: Boolean = false) {
    fun pick(choice: ExploreSort): ExploreSorting =
        if (choice == sort) copy(ascending = !ascending) else copy(sort = choice)
}

enum class ExploreStatus(val status: NovelStatus?, val label: String) {
    ANY(null, "Tous"),
    ONGOING(NovelStatus.ONGOING, "En cours"),
    COMPLETED(NovelStatus.COMPLETED, "Terminé"),
}

/** The filters of Mihon's source filter sheet, where a genre is ignored, included or excluded. */
@Serializable
data class ExploreFilters(
    val included: Set<Long> = emptySet(),
    val excluded: Set<Long> = emptySet(),
    val status: ExploreStatus = ExploreStatus.ANY,
    val sorting: ExploreSorting = ExploreSorting(),
) {
    val active: Int get() = included.size + excluded.size + if (status == ExploreStatus.ANY) 0 else 1

    fun choice(genre: Long): FilterChoice = when (genre) {
        in included -> FilterChoice.Include
        in excluded -> FilterChoice.Exclude
        else -> FilterChoice.Any
    }

    fun choose(genre: Long, choice: FilterChoice): ExploreFilters = copy(
        included = if (choice == FilterChoice.Include) included + genre else included - genre,
        excluded = if (choice == FilterChoice.Exclude) excluded + genre else excluded - genre,
    )
}

/** The chips under the bar, as Mihon's « Populaire », « Récents » and « Filtrer ». */
enum class ExploreListing(val sorting: ExploreSorting?) {
    POPULAR(ExploreSorting(ExploreSort.POPULARITY)),
    LATEST(ExploreSorting(ExploreSort.RECENT)),
    FILTERED(null),
}

@Serializable
data class ExploreFilter(
    val query: String = "",
    val listing: ExploreListing = ExploreListing.POPULAR,
    val filters: ExploreFilters = ExploreFilters(),
) {
    val activeFilters: Int get() = if (listing == ExploreListing.FILTERED) filters.active else 0

    fun toRequest(): NovelFilter {
        val applied = filters.takeIf { listing == ExploreListing.FILTERED } ?: ExploreFilters()
        val sorting = listing.sorting ?: applied.sorting

        return NovelFilter(query = query.trim(), genres = applied.included, excludedGenres = applied.excluded,
            status = applied.status.status, sort = sorting.sort.id,
            ascending = sorting.ascending.takeIf { listing == ExploreListing.FILTERED })
    }
}
