package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.filter.FilterOption
import com.novelrealm.mobile.core.data.source.filter.OptionGroup
import com.novelrealm.mobile.core.data.source.filter.OptionSelect
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The orders of the search, `orderBy`, each ascending or descending, `dir`. */
private val ORDERS = listOf(
    FilterLabel.RELEVANCE to "relevance",
    FilterLabel.POPULARITY to "popularity",
    FilterLabel.SORT_RATING to "rating",
    FilterLabel.LAST_UPDATED to "last_update",
    FilterLabel.RELEASE_DATE to "release_date",
    FilterLabel.FOLLOWERS to "followers",
    FilterLabel.PAGES to "length",
    FilterLabel.VIEWS to "views",
    FilterLabel.TITLE to "title",
    FilterLabel.AUTHOR to "author",
)

/** The statuses of the search, `status`, as many as wanted; none is every status. */
private val STATUSES = listOf(
    FilterOption(FilterLabel.ONGOING.key, "ONGOING"),
    FilterOption(FilterLabel.COMPLETED.key, "COMPLETED"),
    FilterOption(FilterLabel.ON_HIATUS.key, "HIATUS"),
    FilterOption(FilterLabel.INACTIVE.key, "INACTIVE"),
    FilterOption(FilterLabel.CANCELLED.key, "DROPPED"),
    FilterOption(FilterLabel.STUB.key, "STUB"),
)

/** The types of the search, `type`; the first is every type. */
private val TYPES = listOf(
    FilterOption(FilterLabel.ANY.key, "ALL"),
    FilterOption(FilterLabel.ORIGINAL.key, "original"),
    FilterOption(FilterLabel.FAN_FICTION.key, "fanfiction"),
)

private val tagsJson = Json { ignoreUnknownKeys = true }

internal class KeywordFilter : Filter.Text(FilterLabel.KEYWORD.key)

internal class AuthorFilter : Filter.Text(FilterLabel.AUTHOR.key)

internal class OrderFilter : Filter.Sort(FilterLabel.SORT.key, ORDERS.map { it.first.key }.toTypedArray())

internal class StatusFilter : OptionGroup(FilterLabel.STATUS.key, STATUSES)

internal class TypeFilter : OptionSelect(FilterLabel.TYPE.key, TYPES)

/** A tag of the site to include, `tagsAdd`, or to exclude, `tagsRemove`: a genre, a tag or a content warning. */
internal class TagFilter(val slug: String, name: String) : Filter.TriState(name)

internal class TagGroup(label: FilterLabel, tags: List<SiteTag>) :
    Filter.Group<TagFilter>(label.key, tags.map { TagFilter(it.slug, it.name) })

/** A bound of the search, such as the least number of pages, sent as [parameter] when it is a number [bound] takes. */
internal class BoundFilter(label: FilterLabel, val parameter: String, private val bound: Bound) :
    Filter.Text(label.key) {

    /** The bound as the form of the site sends it, or null when the member typed no number it takes. */
    val value: String? get() = bound.parameterOf(state)
}

/** The greatest bounds the search form takes, of the pages of a fiction and of its rating. */
private const val MOST_PAGES = 20_000
private const val BEST_RATING = 5

/**
 * The numbers the inputs of the search form take: a whole number of pages, and a rating by tenths, its decimal written
 * with a point or a comma. Past the greatest, a number is the greatest.
 */
internal enum class Bound(private val typed: Regex, private val greatest: BigDecimal, private val decimals: Int) {
    PAGES(typed = Regex("""\d+"""), greatest = BigDecimal(MOST_PAGES), decimals = 0),
    RATING(typed = Regex("""\d+(?:[.,]\d+)?"""), greatest = BigDecimal(BEST_RATING), decimals = 1),
    ;

    fun parameterOf(state: String): String? = state.trim().takeIf(typed::matches)?.replace(',', '.')?.toBigDecimal()
        ?.min(greatest)?.setScale(decimals, RoundingMode.HALF_UP)?.stripTrailingZeros()?.toPlainString()
}

/** A tag of the search form: [slug] is what the site takes, [name] what it shows. */
@Serializable
internal data class SiteTag(val slug: String, val name: String)

/** The tags of the search form, which the site extends over time: the genres, the other tags, the warnings. */
@Serializable
internal data class SearchTags(
    val genres: List<SiteTag> = emptyList(),
    val tags: List<SiteTag> = emptyList(),
    val warnings: List<SiteTag> = emptyList(),
) {
    fun toJson(): JsonElement = tagsJson.encodeToJsonElement(SearchTags.serializer(), this)
}

internal fun searchTagsFrom(data: JsonElement): SearchTags =
    tagsJson.decodeFromJsonElement(SearchTags.serializer(), data)

/**
 * The tags of the search form of [document]: the buttons of the genres, the choices of the other tags, then the
 * buttons of the content warnings, told apart by where they stand in the form rather than by its English headings.
 */
internal fun searchTagsOf(document: Document): SearchTags {
    val fields = document.select("button.search-tag[data-tag], select[name=tagsAdd] option[value]")

    if (fields.isEmpty()) throw PageChangedException(document.location(), "tags of the search form")

    val firstChoice = fields.indexOfFirst(::isChoice).takeIf { it >= 0 } ?: fields.size
    val lastChoice = fields.indexOfLast(::isChoice)

    return SearchTags(
        genres = fields.take(firstChoice).map(::tagOf),
        tags = fields.filter(::isChoice).map(::tagOf),
        warnings = if (lastChoice < 0) emptyList() else fields.drop(lastChoice + 1).map(::tagOf),
    )
}

/** The filters of the search, those of the tags once [tags] were read from the site. */
internal fun royalRoadFilters(tags: SearchTags?): FilterList = FilterList(
    listOfNotNull(
        KeywordFilter(),
        AuthorFilter(),
        OrderFilter(),
        StatusFilter(),
        TypeFilter(),
        tags?.genres?.takeIf { it.isNotEmpty() }?.let { TagGroup(FilterLabel.GENRES, it) },
        tags?.tags?.takeIf { it.isNotEmpty() }?.let { TagGroup(FilterLabel.TAGS, it) },
        tags?.warnings?.takeIf { it.isNotEmpty() }?.let { TagGroup(FilterLabel.CONTENT_WARNINGS, it) },
        BoundFilter(FilterLabel.MIN_PAGES, "minPages", Bound.PAGES),
        BoundFilter(FilterLabel.MAX_PAGES, "maxPages", Bound.PAGES),
        BoundFilter(FilterLabel.MIN_RATING, "minRating", Bound.RATING),
        BoundFilter(FilterLabel.MAX_RATING, "maxRating", Bound.RATING),
    ),
)

/** The query and the filters of a search, as the parameters of `/fictions/search`. */
internal fun HttpUrl.Builder.addSearch(query: String, filters: FilterList): HttpUrl.Builder = apply {
    query.trim().takeIf(String::isNotEmpty)?.let { addQueryParameter("title", it) }
    filters.filterIsInstance<KeywordFilter>().forEach { addText("keyword", it.state) }
    filters.filterIsInstance<AuthorFilter>().forEach { addText("author", it.state) }
    filters.filterIsInstance<OrderFilter>().mapNotNull(OrderFilter::state).forEach(::addOrder)
    filters.filterIsInstance<StatusFilter>().flatMap(StatusFilter::checkedValues).forEach {
        addQueryParameter("status", it)
    }

    filters.filterIsInstance<TypeFilter>().filter { it.state > 0 }.forEach {
        addQueryParameter("type", it.selectedValue())
    }

    addTags(filters.filterIsInstance<TagGroup>().flatMap { it.state })
    filters.filterIsInstance<BoundFilter>().forEach { bound ->
        bound.value?.let { addQueryParameter(bound.parameter, it) }
    }

    addQueryParameter("globalFilters", "false")
}

private fun HttpUrl.Builder.addText(name: String, value: String) {
    value.trim().takeIf(String::isNotEmpty)?.let { addQueryParameter(name, it) }
}

private fun HttpUrl.Builder.addOrder(selection: Filter.Sort.Selection) {
    ORDERS.getOrNull(selection.index)?.let { (_, order) ->
        addQueryParameter("orderBy", order)
        addQueryParameter("dir", if (selection.ascending) "asc" else "desc")
    }
}

private fun HttpUrl.Builder.addTags(tags: List<TagFilter>) {
    tags.filter(TagFilter::isIncluded).forEach { addQueryParameter("tagsAdd", it.slug) }
    tags.filter(TagFilter::isExcluded).forEach { addQueryParameter("tagsRemove", it.slug) }
}

private fun isChoice(field: Element): Boolean = field.normalName() == "option"

private fun tagOf(field: Element): SiteTag {
    val name = if (isChoice(field)) field.text() else field.attr("data-label").ifBlank { field.text() }

    return SiteTag(field.attr(if (isChoice(field)) "value" else "data-tag").trim(), name.trim())
}
