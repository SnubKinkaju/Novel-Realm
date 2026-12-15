package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import java.util.Locale
import okhttp3.HttpUrl

/** The path of the search of novelbin.com, which its rate limit names. */
internal const val SEARCH_PATH = "search"

/** The listing a search without words or genres pages through, filtered as the site's own listing filters do. */
private const val LISTING_PATH = "sort/top-view-novel"

private const val KEYWORD = "keyword"
private const val GENRES = "genres"
private const val GENRES_EXCLUDE = "genres_exclude"
private const val GENRE_MODE = "genre_mode"
private const val STATUS = "status"
private const val SORT = "sort"
private const val GENRE_SEPARATOR = ","

/** The sorts of the listings and of the search, and the value of `sort`: none is the site's own, popular this week. */
private val SORTS = listOf(
    FilterLabel.POPULARITY to null,
    FilterLabel.RECENTLY_UPDATED to "LASTEST",
    FilterLabel.RECENTLY_ADDED to "NEW",
    FilterLabel.MOST_VIEWED to "ALL_TIME",
    FilterLabel.TOP_RATED to "RATING",
    FilterLabel.MOST_CHAPTERS to "CHAPTERS",
)

/** The statuses, a segment of a listing's path and the `status` of the search. */
private val STATUSES = listOf(
    FilterLabel.ANY to null,
    FilterLabel.ONGOING to "ongoing",
    FilterLabel.COMPLETED to "completed",
)

/** How several genres match, `genre_mode` of the search: all of them unless said otherwise. */
private val GENRE_CONDITIONS = listOf(
    FilterLabel.GENRE_CONDITION_AND to null,
    FilterLabel.GENRE_CONDITION_OR to "OR",
)

/** The genres of the site's advanced search, as it names them; the search takes each in upper case. */
private val GENRE_NAMES = listOf(
    "Action", "Adult", "Adventure", "Comedy", "Drama", "Eastern", "Ecchi", "Fan-fiction", "Fantasy", "Game",
    "Gender bender", "General", "Harem", "Historical", "Horror", "Isekai", "Josei", "Lgbt+", "Litrpg", "Magic",
    "Magical realism", "Martial arts", "Mature", "Mecha", "Military", "Movies", "Mystery", "Psychological",
    "Realistic", "Reincarnation", "Romance", "School life", "Sci-fi", "Seinen", "Shoujo", "Shoujo ai", "Shounen",
    "Shounen ai", "Slice of life", "Smut", "Sports", "Supernatural", "System", "Thriller", "Tragedy", "Urban", "Wuxia",
    "Xianxia", "Xuanhuan", "Yaoi", "Yuri",
)

internal class SortFilter : Filter.Select<String>(FilterLabel.SORT.key, SORTS.labelKeys())

internal class StatusFilter : Filter.Select<String>(FilterLabel.STATUS.key, STATUSES.labelKeys())

/** A genre to include or to exclude, and the value the search takes for it. */
internal class GenreFilter(name: String) : Filter.TriState(name) {
    val value: String = name.uppercase(Locale.ROOT)
}

internal class GenresFilter : Filter.Group<GenreFilter>(FilterLabel.GENRES.key, GENRE_NAMES.map(::GenreFilter))

internal class GenreConditionFilter :
    Filter.Select<String>(FilterLabel.GENRE_CONDITION.key, GENRE_CONDITIONS.labelKeys())

/** The filters of novelbin.com: the sort, the status, the genres and how they match. */
internal fun novelBinFilters(): FilterList =
    FilterList(SortFilter(), StatusFilter(), GenresFilter(), GenreConditionFilter())

/**
 * The address of the page [page] of a search of novelbin.com for [query] with [filters]: `/search` once there are
 * words or genres, otherwise the listing of the most read novels, both sorted and filtered by status.
 */
internal fun novelBinSearchUrl(baseUrl: HttpUrl, page: Int, query: String, filters: FilterList): HttpUrl {
    val genres = filters.filterIsInstance<GenresFilter>().flatMap { it.state }
    val included = genres.filter { it.isIncluded() }.map(GenreFilter::value)
    val excluded = genres.filter { it.isExcluded() }.map(GenreFilter::value)
    val status = filters.selected<StatusFilter, String?>(STATUSES)
    val url = baseUrl.newBuilder()

    if (query.isBlank() && included.isEmpty() && excluded.isEmpty()) {
        url.addPathSegments(LISTING_PATH)
        status?.let(url::addPathSegment)
    } else {
        val condition = filters.selected<GenreConditionFilter, String?>(GENRE_CONDITIONS)

        url.addPathSegment(SEARCH_PATH)
            .addOptional(KEYWORD, query.trim().takeIf(String::isNotEmpty))
            .addOptional(GENRES, included.joinToString(GENRE_SEPARATOR).takeIf(String::isNotEmpty))
            .addOptional(GENRES_EXCLUDE, excluded.joinToString(GENRE_SEPARATOR).takeIf(String::isNotEmpty))
            .addOptional(GENRE_MODE, condition.takeIf { included.isNotEmpty() })
            .addOptional(STATUS, status)
    }

    url.addOptional(SORT, filters.selected<SortFilter, String?>(SORTS))

    return url.build().atPage(page)
}

private fun HttpUrl.Builder.addOptional(name: String, value: String?): HttpUrl.Builder =
    if (value == null) this else addQueryParameter(name, value)

/** The value of the option chosen in the filter [F] of this list, among [options]; the first when it is missing. */
private inline fun <reified F : Filter.Select<String>, V> FilterList.selected(options: List<Pair<FilterLabel, V>>): V {
    val index = filterIsInstance<F>().firstOrNull()?.state ?: 0

    return (options.getOrNull(index) ?: options.first()).second
}

private fun <V> List<Pair<FilterLabel, V>>.labelKeys(): Array<String> = map { it.first.key }.toTypedArray()
