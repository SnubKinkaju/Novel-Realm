package com.novelrealm.mobile.core.data.source.royalroad

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.recorded
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SEARCH = "https://www.royalroad.com/fictions/search"

class RoyalRoadFiltersTest {

    @Test
    fun theTagsOfTheFormAreTheGenresThenTheOtherTagsThenTheWarnings() {
        val tags = searchTagsOf(Jsoup.parse(recorded("royalroad/search.html")))

        assertEquals(16, tags.genres.size)
        assertEquals(SiteTag("action", "Action"), tags.genres.first())
        assertTrue(SiteTag("romance_main", "Romance") in tags.genres)
        assertEquals(72, tags.tags.size)
        assertTrue(SiteTag("genetically_engineered", "Genetically Engineered") in tags.tags)
        assertEquals(SiteTag("loop", "Time Loop"), tags.tags.single { it.slug == "loop" })
        assertEquals(7, tags.warnings.size)
        assertEquals(SiteTag("sexuality", "Sexual Content"), tags.warnings.last())
    }

    @Test
    fun aFormWithoutTheOtherTagsGivesItsButtonsAsGenres() {
        val form = """<button class="search-tag" data-tag="action" data-label="Action">Action</button>"""

        val tags = searchTagsOf(Jsoup.parse(form))

        assertEquals(listOf(SiteTag("action", "Action")), tags.genres)
        assertTrue(tags.tags.isEmpty() && tags.warnings.isEmpty())
    }

    @Test
    fun aPageWithoutTheTagsOfTheSearchFormIsAPageTheSiteChanged() {
        val maintenance = runCatching { searchTagsOf(Jsoup.parse("<h1>Down for maintenance</h1>", SEARCH)) }

        assertTrue(maintenance.exceptionOrNull() is PageChangedException)
    }

    @Test
    fun theTagsAreKeptAsJsonAndReadBack() {
        val tags = SearchTags(genres = listOf(SiteTag("drama", "Drama")), warnings = listOf(SiteTag("gore", "Gore")))

        assertEquals(tags, searchTagsFrom(tags.toJson()))
    }

    @Test
    fun theFiltersWithoutTheTagsOfTheSiteHaveNoTagGroup() {
        val names = royalRoadFilters(null).map { it.name }

        assertEquals(
            listOf("keyword", "author", "sort", "status", "type", "min_pages", "max_pages", "min_rating", "max_rating"),
            names,
        )

        assertTrue(names.all { FilterLabel.of(it) != null })
    }

    @Test
    fun aDescendingOrderAndExcludedTagsGoToTheSearch() {
        val filters = royalRoadFilters(SearchTags(tags = listOf(SiteTag("harem", "Multiple Lovers"))))

        filters.filterIsInstance<OrderFilter>().single().state = Filter.Sort.Selection(5, ascending = false)
        filters.filterIsInstance<TagGroup>().single().state.single().state = Filter.TriState.STATE_EXCLUDE

        val url = SEARCH.toHttpUrl().newBuilder().addSearch("", filters).build()

        assertEquals("orderBy=followers&dir=desc&tagsRemove=harem&globalFilters=false", url.encodedQuery)
    }

    @Test
    fun aBoundIsSentAsTheFormOfTheSiteTakesItOrNotAtAll() {
        val search = { bounds: List<String> ->
            val filters = royalRoadFilters(null)

            filters.filterIsInstance<BoundFilter>().zip(bounds).forEach { (filter, typed) -> filter.state = typed }
            SEARCH.toHttpUrl().newBuilder().addSearch("", filters).build().encodedQuery
        }

        assertEquals("globalFilters=false", search(listOf("100.5", "NaN", "Infinity", "-1")))
        assertEquals("globalFilters=false", search(listOf("1e9", "0x1p3", "4.5.1", "")))
        assertEquals("minPages=0&maxPages=20000&minRating=4.5&maxRating=5&globalFilters=false",
            search(listOf(" 000 ", "50000", "4,5", "7")))
    }

    @Test
    fun noFilterLeavesTheSearchToTheDefaultsOfTheSite() {
        val url = SEARCH.toHttpUrl().newBuilder().addSearch("  ", royalRoadFilters(null)).build()

        assertEquals("globalFilters=false", url.encodedQuery)
    }
}
