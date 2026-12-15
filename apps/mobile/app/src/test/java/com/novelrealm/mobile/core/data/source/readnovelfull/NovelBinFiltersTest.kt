package com.novelrealm.mobile.core.data.source.readnovelfull

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

private val BASE_URL = "https://novelbin.com".toHttpUrl()

private fun HttpUrl.pathAndQuery(): String = encodedPath + encodedQuery?.let { "?$it" }.orEmpty()

/** The filters of novelbin.com with [sort], [status] and [condition] chosen, and [genres] set to their state. */
private fun filters(sort: Int = 0, status: Int = 0, condition: Int = 0, genres: Map<String, Int> = emptyMap()) =
    novelBinFilters().apply {
        filterIsInstance<SortFilter>().single().state = sort
        filterIsInstance<StatusFilter>().single().state = status
        filterIsInstance<GenreConditionFilter>().single().state = condition
        filterIsInstance<GenresFilter>().single().state.forEach { it.state = genres[it.name] ?: it.state }
    }

class NovelBinFiltersTest {

    @Test
    fun theFiltersAreTheSortTheStatusTheGenresAndHowTheyMatch() {
        val filters = novelBinFilters()
        val labels = listOf(FilterLabel.SORT, FilterLabel.STATUS, FilterLabel.GENRES, FilterLabel.GENRE_CONDITION)

        assertEquals(labels.map { it.key }, filters.map { it.name })
        assertArrayEquals(
            arrayOf("sort_popular", "sort_updated", "sort_added", "sort_views", "sort_top_rated", "sort_most_chapters"),
            filters.filterIsInstance<SortFilter>().single().values,
        )

        assertArrayEquals(
            arrayOf("any", "status_ongoing", "status_completed"),
            filters.filterIsInstance<StatusFilter>().single().values,
        )
    }

    @Test
    fun eachGenreTakesTheValueOfTheSiteInUpperCase() {
        val genres = novelBinFilters().filterIsInstance<GenresFilter>().single().state

        assertEquals(51, genres.size)
        assertEquals("Action" to "ACTION", genres.first().name to genres.first().value)
        assertEquals("GENDER BENDER", genres.single { it.name == "Gender bender" }.value)
        assertEquals("LGBT+", genres.single { it.name == "Lgbt+" }.value)
    }

    @Test
    fun withoutWordsNorGenresTheFiltersApplyToTheListingOfTheMostRead() {
        val url = novelBinSearchUrl(BASE_URL, 1, " ", filters())

        assertEquals("/sort/top-view-novel", url.pathAndQuery())
    }

    @Test
    fun theStatusOfAListingIsASegmentOfItsPathAndItsSortAParameter() {
        val url = novelBinSearchUrl(BASE_URL, 2, "", filters(sort = 5, status = 2))

        assertEquals("/sort/top-view-novel/completed?sort=CHAPTERS&page=2", url.pathAndQuery())
    }

    @Test
    fun aSearchSendsItsWordsItsGenresTheirConditionItsStatusAndItsSort() {
        val genres = mapOf(
            "Fantasy" to Filter.TriState.STATE_INCLUDE,
            "Romance" to Filter.TriState.STATE_INCLUDE,
            "Harem" to Filter.TriState.STATE_EXCLUDE,
        )

        val url = novelBinSearchUrl(BASE_URL, 2, " dragon ", filters(4, 1, 1, genres))

        assertEquals(
            "/search?keyword=dragon&genres=FANTASY%2CROMANCE&genres_exclude=HAREM&genre_mode=OR&status=ongoing" +
                "&sort=RATING&page=2",
            url.pathAndQuery(),
        )
    }

    @Test
    fun aGenreAloneSearchesWithoutWordsAndEveryGenreMatchingByDefault() {
        val genres = mapOf("Gender bender" to Filter.TriState.STATE_INCLUDE, "Lgbt+" to Filter.TriState.STATE_INCLUDE)

        val url = novelBinSearchUrl(BASE_URL, 1, "", filters(genres = genres))

        assertEquals("/search?genres=GENDER%20BENDER%2CLGBT%2B", url.pathAndQuery())
    }

    @Test
    fun theConditionOfTheGenresIsLeftOutWhenNoGenreIsIncluded() {
        val genres = mapOf("Harem" to Filter.TriState.STATE_EXCLUDE)

        val url = novelBinSearchUrl(BASE_URL, 1, "", filters(condition = 1, genres = genres))

        assertEquals("/search?genres_exclude=HAREM", url.pathAndQuery())
    }

    @Test
    fun aSearchWithoutFiltersSendsItsWordsAlone() {
        val url = novelBinSearchUrl(BASE_URL, 1, "dragon", FilterList())

        assertEquals("/search?keyword=dragon", url.pathAndQuery())
    }
}
