package com.novelrealm.mobile.core.data.source.wattpad

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import okhttp3.HttpUrl

/** The value of `filter` for the stories read most these days, which a category always takes. */
internal const val HOT = "hot"

/** The value of `filter` for the stories with the latest new part. */
internal const val NEW = "new"

/** The orders of `/api/v3/stories`: the label of each, and the value of `filter`. */
private val SORTS = listOf(FilterLabel.POPULARITY to HOT, FilterLabel.RECENTLY_UPDATED to NEW)

/** The categories of Wattpad, by the id the site gives each, in the order of the site's own menu. */
private val CATEGORIES = listOf(
    FilterLabel.GENRE_ROMANCE to 4,
    FilterLabel.GENRE_ACTION to 14,
    FilterLabel.GENRE_ADVENTURE to 11,
    FilterLabel.GENRE_FANTASY to 3,
    FilterLabel.GENRE_SCIENCE_FICTION to 5,
    FilterLabel.GENRE_MYSTERY_THRILLER to 8,
    FilterLabel.GENRE_HORROR to 9,
    FilterLabel.GENRE_PARANORMAL to 12,
    FilterLabel.GENRE_WEREWOLF to 22,
    FilterLabel.GENRE_VAMPIRE to 18,
    FilterLabel.GENRE_HISTORICAL_FICTION to 23,
    FilterLabel.GENRE_TEEN_FICTION to 1,
    FilterLabel.GENRE_CHICK_LIT to 24,
    FilterLabel.GENRE_HUMOR to 7,
    FilterLabel.GENRE_POETRY to 2,
    FilterLabel.GENRE_SHORT_STORY to 17,
    FilterLabel.GENRE_GENERAL_FICTION to 21,
    FilterLabel.GENRE_SPIRITUAL to 13,
    FilterLabel.GENRE_NON_FICTION to 16,
    FilterLabel.GENRE_CLASSICS to 10,
    FilterLabel.GENRE_FANFICTION to 6,
    FilterLabel.GENRE_RANDOM to 19,
)

internal class SortFilter : Filter.Select<String>(FilterLabel.SORT.key, SORTS.map { it.first.key }.toTypedArray())

/** One category, or every one with the first choice. */
internal class CategoryFilter : Filter.Select<String>(
    FilterLabel.CATEGORY.key,
    (listOf(FilterLabel.ANY.key) + CATEGORIES.map { it.first.key }).toTypedArray(),
) {
    fun categoryId(): Int? = CATEGORIES.getOrNull(state - 1)?.second
}

/** The filters of the listings, which a search by words does not take. */
internal fun wattpadFilters(): FilterList = FilterList(
    Filter.Header(FilterLabel.QUERY_IGNORES_FILTERS.key),
    SortFilter(),
    CategoryFilter(),
    Filter.Header(FilterLabel.CATEGORY_HINT.key),
)

/**
 * The parameters of a search: the words alone, the site answering in the language of its cookie, or else the order
 * and the category of the listing in [languageId].
 */
internal fun HttpUrl.Builder.addSearch(query: String, filters: FilterList, languageId: Int): HttpUrl.Builder =
    if (query.isNotBlank()) addQueryParameter("query", query.trim()) else addFilters(filters, languageId)

/** The listing [filter] of the stories in [languageId]. */
internal fun HttpUrl.Builder.addListing(filter: String, languageId: Int): HttpUrl.Builder =
    addQueryParameter("filter", filter).addQueryParameter("language", languageId.toString())

// The site answers a category of the newest stories with an empty list, so a category lists its hot stories.
private fun HttpUrl.Builder.addFilters(filters: FilterList, languageId: Int): HttpUrl.Builder {
    val category = filters.filterIsInstance<CategoryFilter>().firstOrNull()?.categoryId()
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.state ?: 0
    val filter = if (category != null) HOT else (SORTS.getOrNull(sort) ?: SORTS.first()).second

    return addListing(filter, languageId).apply { category?.let { addQueryParameter("category", it.toString()) } }
}
