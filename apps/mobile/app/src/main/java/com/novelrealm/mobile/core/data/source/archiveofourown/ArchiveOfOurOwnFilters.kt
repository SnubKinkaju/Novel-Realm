package com.novelrealm.mobile.core.data.source.archiveofourown

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.filter.FilterOption
import com.novelrealm.mobile.core.data.source.filter.OptionGroup
import com.novelrealm.mobile.core.data.source.filter.OptionSelect
import okhttp3.HttpUrl

internal const val POPULAR_SORT = "kudos_count"

internal const val LATEST_SORT = "revised_at"

private const val RELEVANCE_SORT = "_score"

private val SORTS = listOf(
    FilterLabel.RELEVANCE to RELEVANCE_SORT,
    FilterLabel.KUDOS to POPULAR_SORT,
    FilterLabel.HITS to "hits",
    FilterLabel.BOOKMARKS to "bookmarks_count",
    FilterLabel.COMMENTS to "comments_count",
    FilterLabel.WORD_COUNT to "word_count",
    FilterLabel.DATE_UPDATED to LATEST_SORT,
    FilterLabel.DATE_POSTED to "created_at",
    FilterLabel.TITLE to "title_to_sort_on",
    FilterLabel.AUTHOR to "authors_to_sort_on",
)

private val RATINGS = options(
    FilterLabel.ANY to "",
    FilterLabel.NOT_RATED to "9",
    FilterLabel.GENERAL_AUDIENCES to "10",
    FilterLabel.TEEN_AND_UP to "11",
    FilterLabel.MATURE to "12",
    FilterLabel.EXPLICIT to "13",
)

private val COMPLETION = options(FilterLabel.ANY to "", FilterLabel.ONGOING to "F", FilterLabel.COMPLETED to "T")

private val WARNINGS = options(
    FilterLabel.WARNINGS_NOT_USED to "14",
    FilterLabel.NO_WARNINGS to "16",
    FilterLabel.VIOLENCE to "17",
    FilterLabel.CHARACTER_DEATH to "18",
    FilterLabel.NON_CON to "19",
    FilterLabel.UNDERAGE to "20",
)

/** The symbols of the categories read the same in every language, so they have no translation. */
private val CATEGORIES = listOf(
    FilterOption("F/F", "116"),
    FilterOption("F/M", "22"),
    FilterOption("Gen", "21"),
    FilterOption("M/M", "23"),
    FilterOption("Multi", "2246"),
    FilterOption(FilterLabel.OTHER_CATEGORY.key, "24"),
)

// Mihon's sheet gives an order tapped the direction of the one chosen before it, so the order starts chosen, as those
// of keiyoushi do: relevance, the most first, which makes the first order tapped come the most first too.
private val DEFAULT_ORDER = Filter.Sort.Selection(SORTS.indexOfFirst { it.second == RELEVANCE_SORT }, ascending = false)

internal class SortFilter : Filter.Sort(FilterLabel.SORT.key, SORTS.map { it.first.key }.toTypedArray(), DEFAULT_ORDER)

internal class RatingFilter : OptionSelect(FilterLabel.RATING.key, RATINGS)

internal class CompletionFilter : OptionSelect(FilterLabel.STATUS.key, COMPLETION)

/** Included, only the crossovers between fandoms; excluded, none of them. */
internal class CrossoverFilter : Filter.TriState(FilterLabel.CROSSOVERS.key)

internal class SingleChapterFilter : Filter.CheckBox(FilterLabel.SINGLE_CHAPTER.key)

internal class WarningsFilter : OptionGroup(FilterLabel.WARNINGS.key, WARNINGS)

internal class CategoriesFilter : OptionGroup(FilterLabel.CATEGORIES.key, CATEGORIES)

internal class SearchField(label: FilterLabel, val parameter: String) : Filter.Text(label.key)

internal fun archiveOfOurOwnFilters(): FilterList = FilterList(
    SortFilter(),
    RatingFilter(),
    CompletionFilter(),
    CrossoverFilter(),
    SingleChapterFilter(),
    WarningsFilter(),
    CategoriesFilter(),
    Filter.Separator(),
    Filter.Header(FilterLabel.TAGS_HINT.key),
    SearchField(FilterLabel.FANDOMS, "fandom_names"),
    SearchField(FilterLabel.CHARACTERS, "character_names"),
    SearchField(FilterLabel.RELATIONSHIPS, "relationship_names"),
    SearchField(FilterLabel.ADDITIONAL_TAGS, "freeform_names"),
    SearchField(FilterLabel.EXCLUDED_TAGS, "excluded_tag_names"),
    SearchField(FilterLabel.AUTHOR, "creators"),
    SearchField(FilterLabel.WORD_RANGE, "word_count"),
)

internal fun HttpUrl.Builder.addSearch(query: String, filters: FilterList): HttpUrl.Builder = apply {
    val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.state
    val chosen = sort?.let { SORTS.getOrNull(it.index)?.second } ?: RELEVANCE_SORT

    // Relevance weighs the words of the search: without any, the works come in the order of the popular ones.
    val column = if (chosen == RELEVANCE_SORT && query.isBlank()) POPULAR_SORT else chosen

    addSearchParameter("query", query.trim())
    filters.forEach(::addFilter)
    addSort(column, ascending = sort?.ascending == true)
}

internal fun HttpUrl.Builder.addSort(column: String, ascending: Boolean = false): HttpUrl.Builder =
    addSearchParameter("sort_column", column).addSearchParameter("sort_direction", if (ascending) "asc" else "desc")

private fun HttpUrl.Builder.addFilter(filter: Filter<*>) {
    when (filter) {
        is RatingFilter -> addSearchParameter("rating_ids", filter.selectedValue())
        is CompletionFilter -> addSearchParameter("complete", filter.selectedValue())
        is CrossoverFilter -> addSearchParameter("crossover", filter.crossoverValue())
        is SingleChapterFilter -> addSearchParameter("single_chapter", if (filter.state) "1" else "")
        is WarningsFilter -> addSearchList("archive_warning_ids", filter.checkedValues())
        is CategoriesFilter -> addSearchList("category_ids", filter.checkedValues())
        is SearchField -> addSearchParameter(filter.parameter, commaList(filter.state))
        else -> Unit
    }
}

// A value left empty is a filter left unset, which the site would read as a search for nothing.
private fun HttpUrl.Builder.addSearchParameter(name: String, value: String): HttpUrl.Builder = apply {
    if (value.isNotEmpty()) addQueryParameter("work_search[$name]", value)
}

private fun HttpUrl.Builder.addSearchList(name: String, values: List<String>) {
    values.forEach { addQueryParameter("work_search[$name][]", it) }
}

private fun CrossoverFilter.crossoverValue(): String = when {
    isIncluded() -> "T"
    isExcluded() -> "F"
    else -> ""
}

private fun commaList(text: String): String = text.split(',').map(String::trim).filter(String::isNotEmpty)
    .joinToString(",")

private fun options(vararg options: Pair<FilterLabel, String>): List<FilterOption> =
    options.map { (label, value) -> FilterOption(label.key, value) }
