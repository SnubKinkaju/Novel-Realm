package com.novelrealm.mobile.core.data.source.chikari

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import okhttp3.HttpUrl

/** The sorts of `/api/series`: the label of each, and the value the site takes. */
private val SORTS = listOf(
    FilterLabel.POPULARITY to "popular",
    FilterLabel.TOP_RATED to "top_rated",
    FilterLabel.COMPLETE_AND_BINGEABLE to "bingeable",
    FilterLabel.HIDDEN_GEMS to "gems",
    FilterLabel.RECENTLY_UPDATED to "updated",
    FilterLabel.RECENTLY_ADDED to "added",
    FilterLabel.MOST_BOOKMARKED to "most_bookmarked",
)

/** The statuses the site filters by, one at a time; it calls ongoing novels releasing. */
private val STATUSES = listOf(
    FilterLabel.ANY to null,
    FilterLabel.ONGOING to "releasing",
    FilterLabel.COMPLETED to "completed",
)

internal class SortFilter : Filter.Select<String>(FilterLabel.SORT.key, SORTS.labelKeys())

internal class StatusFilter : Filter.Select<String>(FilterLabel.STATUS.key, STATUSES.labelKeys())

/** A genre to include or to exclude; several included genres must all match. */
internal class GenreFilter(val slug: String, name: String) : Filter.TriState(name)

internal class GenresFilter(genres: List<GenreFilter>) : Filter.Group<GenreFilter>(FilterLabel.GENRES.key, genres)

/** The filters of the search, the genres among them once [genres] were fetched from the site. */
internal fun chikariFilters(genres: List<Genre>): FilterList {
    val named = genres.filter { it.slug.isNotBlank() && it.name.isNotBlank() }.map { GenreFilter(it.slug, it.name) }
    val genresFilter = named.takeIf { it.isNotEmpty() }?.let(::GenresFilter)

    return FilterList(listOfNotNull(SortFilter(), StatusFilter(), genresFilter))
}

/** The query and the filters of a search, as the parameters of `/api/series`. */
internal fun HttpUrl.Builder.addSearch(query: String, filters: FilterList): HttpUrl.Builder = apply {
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.state ?: 0
    val status = filters.filterIsInstance<StatusFilter>().firstOrNull()?.let { STATUSES.getOrNull(it.state)?.second }
    val genres = filters.filterIsInstance<GenresFilter>().flatMap { it.state }

    if (query.isNotBlank()) addQueryParameter("q", query.trim())

    addQueryParameter("sort", (SORTS.getOrNull(sort) ?: SORTS.first()).second)
    status?.let { addQueryParameter("status", it) }
    genres.filter { it.isIncluded() }.forEach { addQueryParameter("genre", it.slug) }
    genres.filter { it.isExcluded() }.forEach { addQueryParameter("genre_exclude", it.slug) }
}

private fun List<Pair<FilterLabel, String?>>.labelKeys(): Array<String> = map { it.first.key }.toTypedArray()
