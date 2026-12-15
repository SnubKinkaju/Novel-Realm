// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/:
// Filters.kt; Models.kt: GenreRoute, here SiteGenre; Madara.kt: getFilterList, sort and addFilters; MadaraNoAjax.kt:
// getFilterList; MadaraBase.kt: fetchFilterData.
// Modified for Novel Realm: the options of the filters read from the theme and site files, labelled by the keys of
// FilterLabel; the adult filter read by the value of its option rather than by its position; the form of the search
// written by a class of its own, which keeps the indices of the queries.
package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.filter.FilterOption
import com.novelrealm.mobile.core.data.source.filter.OptionGroup
import com.novelrealm.mobile.core.data.source.filter.OptionSelect
import com.novelrealm.mobile.core.data.source.filter.ThemeFilterOptions
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The value of the genre condition that asks for every genre ticked rather than any of them. */
private const val ALL_GENRES = "1"

/** The values of the adult filter: without the adult novels, or with them alone. */
private const val ADULT_NONE = "0"
private const val ADULT_ONLY = "1"

private val genreJson = Json { ignoreUnknownKeys = true }
private val genreListSerializer = ListSerializer(SiteGenre.serializer())

/** A genre of a site: its name, the slug the search takes and the path of its archive. */
@Serializable
data class SiteGenre(val name: String, val slug: String, val path: String)

internal class TaxonomyFilter(name: String, val taxonomy: String) : Filter.Text(name)

internal class StatusFilter(options: List<FilterOption>) : OptionGroup(FilterLabel.STATUS.key, options)

internal class SortFilter(options: List<FilterOption>) : OptionSelect(FilterLabel.SORT.key, options)

internal class AdultFilter(options: List<FilterOption>) : OptionSelect(FilterLabel.ADULT.key, options)

internal class GenreConditionFilter(options: List<FilterOption>) :
    OptionSelect(FilterLabel.GENRE_CONDITION.key, options)

internal class GenreList(genres: List<SiteGenre>) :
    OptionGroup(FilterLabel.GENRES.key, genres.map { FilterOption(it.name, it.slug) })

/** One genre of the site to browse, of the archive pages; the first choice is every genre. */
internal class SingleGenreFilter(private val genres: List<SiteGenre>) : Filter.Select<String>(
    FilterLabel.GENRES.key,
    (listOf(FilterLabel.ANY.key) + genres.map(SiteGenre::name)).toTypedArray(),
) {
    fun genre(): SiteGenre? = genres.getOrNull(state - 1)
}

/** The filters of the search of `admin-ajax.php`, with [genres] once fetched. */
internal fun madaraFilters(options: ThemeFilterOptions, genres: List<SiteGenre>): FilterList = FilterList(
    buildList {
        add(TaxonomyFilter(FilterLabel.AUTHOR.key, "wp-manga-author"))
        add(TaxonomyFilter(FilterLabel.ARTIST.key, "wp-manga-artist"))
        add(TaxonomyFilter(FilterLabel.YEAR.key, "wp-manga-release"))
        add(StatusFilter(options.status))
        add(SortFilter(options.orderBy))
        add(AdultFilter(options.adult))

        if (genres.isNotEmpty()) {
            add(Filter.Separator())
            add(Filter.Header(FilterLabel.GENRES_HINT.key))
            add(GenreConditionFilter(options.genreCondition))
            add(GenreList(genres))
        }
    },
)

/** The filters of the archive pages: an order, and one genre once the genres are fetched. */
internal fun madaraNoAjaxFilters(options: ThemeFilterOptions, genres: List<SiteGenre>): FilterList =
    FilterList(listOfNotNull(SortFilter(options.orderBy), genres.takeIf { it.isNotEmpty() }?.let(::SingleGenreFilter)))

/** Adds [filters] to the form of `madara_load_more`, its meta queries from [firstMetaIndex]. */
internal fun FormBody.Builder.addMadaraFilters(filters: FilterList, firstMetaIndex: Int) {
    val query = MadaraQuery(this, firstMetaIndex)
    val genres = filters.filterIsInstance<GenreList>().firstOrNull()?.checkedValues().orEmpty()

    filters.forEach { filter ->
        when (filter) {
            is TaxonomyFilter -> query.taxonomy(filter.taxonomy, filter.state)
            is StatusFilter -> query.statuses(filter.checkedValues())
            is SortFilter -> query.order(filter.selectedValue())
            is AdultFilter -> query.adult(filter.selectedValue())
            is GenreConditionFilter -> if (filter.selectedValue() == ALL_GENRES) query.allGenres(genres)
            is GenreList -> query.genres(genres)
            else -> Unit
        }
    }
}

/** Sorts the novels by the number in their meta [key], the largest first. */
internal fun FormBody.Builder.sortByMeta(key: String) {
    add("vars[orderby]", "meta_value_num")
    add("vars[meta_key]", key)
    add("vars[order]", "DESC")
}

/** The genres listed in [document], the archive of the site, as the filters keep them. */
internal fun siteGenresOf(document: Document, settings: MadaraSettings): List<SiteGenre> =
    document.select(settings.catalogue.filters.genresSelector)
        .select("a[href*='/${settings.site.genrePath}/']")
        .mapNotNull(::genreOf)
        .distinctBy(SiteGenre::slug)

/** The genres kept as the data of the filters; an [IllegalArgumentException] when it is not a list of genres. */
internal fun siteGenres(data: JsonElement?): List<SiteGenre> =
    data?.let { genreJson.decodeFromJsonElement(genreListSerializer, it) }.orEmpty()

internal fun List<SiteGenre>.toJson(): JsonElement = genreJson.encodeToJsonElement(genreListSerializer, this)

private fun genreOf(link: Element): SiteGenre? {
    val path = link.absUrl("href").toHttpUrlOrNull()?.encodedPath ?: return null
    val slug = path.trimEnd('/').substringAfterLast('/')

    return if (slug.isEmpty() || link.text().isBlank()) null else SiteGenre(link.text(), slug, path)
}

/**
 * The query of a search of WP Manga, written in [form]: its meta queries from [metaIndex], its taxonomy queries from
 * 0, each index taken by one query; the genres and their condition share the index after the other taxonomies.
 */
private class MadaraQuery(private val form: FormBody.Builder, private var metaIndex: Int) {

    private var taxonomyIndex = 0

    fun taxonomy(taxonomy: String, term: String) {
        if (term.isBlank()) return

        form.add("vars[tax_query][$taxonomyIndex][taxonomy]", taxonomy)
        form.add("vars[tax_query][$taxonomyIndex][field]", "name")
        form.add("vars[tax_query][$taxonomyIndex][terms]", term)
        taxonomyIndex++
    }

    fun statuses(values: List<String>) {
        if (values.isEmpty()) return

        form.add("vars[meta_query][$metaIndex][key]", "_wp_manga_status")
        form.add("vars[meta_query][$metaIndex][compare]", "IN")
        values.forEachIndexed { i, value -> form.add("vars[meta_query][$metaIndex][value][$i]", value) }
        metaIndex++
    }

    fun order(value: String) {
        when (value) {
            "latest" -> form.sortByMeta("_latest_update")
            "alphabet" -> form.add("vars[orderby]", "post_title").add("vars[order]", "ASC")
            "rating" -> rating()
            "trending" -> form.sortByMeta("_wp_manga_week_views_value")
            "views" -> form.sortByMeta("_wp_manga_views")
            "new-manga" -> form.add("vars[orderby]", "date").add("vars[order]", "DESC")
        }
    }

    fun adult(value: String) {
        val compare = when (value) {
            ADULT_NONE -> "not exists"
            ADULT_ONLY -> "exists"
            else -> return
        }

        form.add("vars[meta_query][$metaIndex][key]", "manga_adult_content")
        form.add("vars[meta_query][$metaIndex][compare]", compare)
        metaIndex++
    }

    fun allGenres(genres: List<String>) {
        if (genres.isNotEmpty()) form.add("vars[tax_query][$taxonomyIndex][operator]", "AND")
    }

    fun genres(slugs: List<String>) {
        if (slugs.isEmpty()) return

        form.add("vars[tax_query][$taxonomyIndex][taxonomy]", "wp-manga-genre")
        form.add("vars[tax_query][$taxonomyIndex][field]", "slug")
        slugs.forEachIndexed { i, slug -> form.add("vars[tax_query][$taxonomyIndex][terms][$i]", slug) }
    }

    // The plugin spells its key of the average "avarage".
    private fun rating() {
        form.add("vars[meta_query][query_average_reviews][key]", "_manga_avarage_reviews")
        form.add("vars[meta_query][query_average_reviews][compare]", "EXISTS")
        form.add("vars[meta_query][query_total_reviews][key]", "_manga_total_votes")
        form.add("vars[meta_query][query_total_reviews][compare]", "EXISTS")
        form.add("vars[orderby][query_average_reviews]", "DESC")
        form.add("vars[orderby][query_total_reviews]", "DESC")
    }
}
