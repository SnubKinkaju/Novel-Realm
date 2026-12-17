package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.filter.FilterOption
import com.novelrealm.mobile.core.data.source.filter.OptionSelect
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.HttpUrl

private val SORTS = listOf(
    FilterOption(FilterLabel.DEFAULT_ORDER.key, ""),
    FilterOption(FilterLabel.RECENTLY_UPDATED.key, "latest"),
    FilterOption(FilterLabel.MOST_VIEWED.key, "views"),
    FilterOption(FilterLabel.TOP_RATED.key, "rating"),
    FilterOption(FilterLabel.RECENTLY_ADDED.key, "createdAt"),
    FilterOption(FilterLabel.MOST_CHAPTERS.key, "chapters"),
    FilterOption(FilterLabel.ALPHABETICAL.key, "name"),
    FilterOption(FilterLabel.REVERSE_ALPHABETICAL.key, "name"),
)

private val STATUSES = listOf(
    FilterOption(FilterLabel.ANY.key, ""),
    FilterOption(FilterLabel.ONGOING.key, "ONGOING"),
    FilterOption(FilterLabel.COMPLETED.key, "COMPLETED"),
    FilterOption(FilterLabel.ON_HIATUS.key, "HIATUS"),
)

private val TYPES = listOf(
    FilterOption(FilterLabel.ANY.key, ""),
    FilterOption(FilterLabel.ORIGINAL.key, "ORIGINAL"),
    FilterOption(FilterLabel.TRANSLATED.key, "TRANSLATED"),
    FilterOption(FilterLabel.WEB_NOVEL.key, "WEB_NOVEL"),
    FilterOption(FilterLabel.LIGHT_NOVEL.key, "LIGHT_NOVEL"),
)

private val RATING = Regex("""[0-4](?:[.,]\d+)?|5(?:[.,]0+)?""")

internal class SortFilter : OptionSelect(FilterLabel.SORT.key, SORTS) {
    val direction: String get() = if (values.getOrNull(state) == FilterLabel.ALPHABETICAL.key) "asc" else "desc"
}

internal class StatusFilter : OptionSelect(FilterLabel.STATUS.key, STATUSES)

internal class TypeFilter : OptionSelect(FilterLabel.TYPE.key, TYPES)

/** The site's authorsOnly filter includes works published by its authors under several novel types. */
internal class AuthorsFilter : Filter.CheckBox(FilterLabel.NOVEL_FRANCE_AUTHORS.key)

internal class ChapterBound(label: FilterLabel, val parameter: String) : Filter.Text(label.key)

internal class RatingFilter : Filter.Text(FilterLabel.MIN_RATING.key)

internal class GenreFilter(val slug: String, name: String) : Filter.TriState(name)

internal class GenresFilter(genres: List<GenreFilter>) : Filter.Group<GenreFilter>(FilterLabel.GENRES.key, genres)

internal fun novelFranceFilters(data: JsonElement?): FilterList {
    val genres = data?.let { novelFranceJson.decodeFromJsonElement<List<NovelFranceGenre>>(it) }.orEmpty()
        .filter { it.name.isNotBlank() && it.slug.isNotBlank() }
        .map { GenreFilter(it.slug, it.name) }

    return FilterList(
        listOfNotNull(
            SortFilter(),
            StatusFilter(),
            TypeFilter(),
            AuthorsFilter(),
            genres.takeIf { it.isNotEmpty() }?.let(::GenresFilter),
            ChapterBound(FilterLabel.MIN_CHAPTERS, "minChapters"),
            ChapterBound(FilterLabel.MAX_CHAPTERS, "maxChapters"),
            RatingFilter(),
        ),
    )
}

internal fun HttpUrl.Builder.addSearch(query: String, filters: FilterList): HttpUrl.Builder = apply {
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()
    val status = filters.filterIsInstance<StatusFilter>().firstOrNull()?.selectedValue()
    val type = filters.filterIsInstance<TypeFilter>().firstOrNull()?.selectedValue()
    val genres = filters.filterIsInstance<GenresFilter>().flatMap { it.state }

    if (query.isNotBlank()) addQueryParameter("q", query.trim())

    if (sort != null && sort.selectedValue().isNotEmpty()) {
        addQueryParameter("sortBy", sort.selectedValue())
        addQueryParameter("sortOrder", sort.direction)
    }

    if (!status.isNullOrEmpty()) addQueryParameter("status", status)

    if (!type.isNullOrEmpty()) addQueryParameter("type", type)

    if (filters.any { it is AuthorsFilter && it.state }) addQueryParameter("authorsOnly", "true")

    addGenres("genres", genres.filter(GenreFilter::isIncluded))
    addGenres("excludeGenres", genres.filter(GenreFilter::isExcluded))
    addBounds(filters)
}

private fun HttpUrl.Builder.addGenres(parameter: String, genres: List<GenreFilter>) {
    if (genres.isNotEmpty()) addQueryParameter(parameter, genres.joinToString(",") { it.slug })
}

private fun HttpUrl.Builder.addBounds(filters: FilterList) {
    filters.filterIsInstance<ChapterBound>().forEach { bound ->
        val count = bound.state.trim().toIntOrNull()

        if (count != null && count > 0) addQueryParameter(bound.parameter, count.toString())
    }

    val rating = filters.filterIsInstance<RatingFilter>().firstOrNull()?.state?.trim()

    if (rating != null && RATING.matches(rating)) addQueryParameter("minRating", rating.replace(',', '.'))
}
