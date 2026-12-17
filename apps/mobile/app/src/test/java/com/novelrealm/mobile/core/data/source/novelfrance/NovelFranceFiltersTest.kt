package com.novelrealm.mobile.core.data.source.novelfrance

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val GENRES = novelFranceJson.parseToJsonElement(
    """[
        {"slug":"action","name":"Action","_count":{"novels":627}},
        {"slug":"syst-me","name":"System"},
        {"slug":"romance","name":"Romance"},
        {"slug":"orphan","name":""}
    ]""",
)

private fun FilterList.search(query: String = ""): HttpUrl =
    "https://novelfrance.fr/api/search".toHttpUrl().newBuilder().addSearch(query, this).build()

class NovelFranceFiltersTest {

    @Test
    fun theDefaultSearchKeepsTheSiteOrderBeforeAndAfterFetchingGenres() {
        assertNull(novelFranceFilters(null).search(" ").query)
        assertEquals("q=Shadow Slave", novelFranceFilters(GENRES).search(" Shadow Slave ").query)
        assertEquals("q=Guiltythree", FilterList().search("Guiltythree").query)
    }

    @Test
    fun allFourNovelTypesCanBeSelectedIndependentlyOfTheAuthorsFilter() {
        val filters = novelFranceFilters(null)
        val type = filters.filterIsInstance<TypeFilter>().single()

        type.state = type.values.indexOf(FilterLabel.ORIGINAL.key)
        assertEquals("type=ORIGINAL", filters.search().query)

        type.state = type.values.indexOf(FilterLabel.TRANSLATED.key)
        assertEquals("q=Guiltythree&type=TRANSLATED", filters.search("Guiltythree").query)

        type.state = type.values.indexOf(FilterLabel.LIGHT_NOVEL.key)
        assertEquals("type=LIGHT_NOVEL", filters.search().query)

        type.state = type.values.indexOf(FilterLabel.WEB_NOVEL.key)
        filters.filterIsInstance<AuthorsFilter>().single().state = true
        assertEquals("type=WEB_NOVEL&authorsOnly=true", filters.search().query)

        type.state = type.values.indexOf(FilterLabel.ANY.key)
        assertEquals("authorsOnly=true", filters.search().query)
    }

    @Test
    fun genresUseTheSiteSlugsWithOneListToIncludeAndOneToExclude() {
        val filters = novelFranceFilters(GENRES)
        val genres = filters.filterIsInstance<GenresFilter>().single().state

        assertEquals(listOf("Action", "System", "Romance"), genres.map { it.name })

        genres.first().state = Filter.TriState.STATE_INCLUDE
        genres.single { it.name == "System" }.state = Filter.TriState.STATE_INCLUDE
        genres.last().state = Filter.TriState.STATE_EXCLUDE

        val url = filters.search()

        assertEquals(listOf("action,syst-me"), url.queryParameterValues("genres"))
        assertEquals("romance", url.queryParameter("excludeGenres"))
    }

    @Test
    fun authorsStatusRatingAndChapterCountsCanBeCombinedWithTheQuery() {
        val filters = novelFranceFilters(null)
        val status = filters.filterIsInstance<StatusFilter>().single()
        val bounds = filters.filterIsInstance<ChapterBound>()

        status.state = status.values.indexOf(FilterLabel.ON_HIATUS.key)
        filters.filterIsInstance<AuthorsFilter>().single().state = true
        filters.filterIsInstance<RatingFilter>().single().state = " 4,5 "
        bounds.single { it.name == FilterLabel.MIN_CHAPTERS.key }.state = "10"
        bounds.single { it.name == FilterLabel.MAX_CHAPTERS.key }.state = "500"

        val url = filters.search(" A & B ")

        assertEquals("A & B", url.queryParameter("q"))
        assertEquals("HIATUS", url.queryParameter("status"))
        assertEquals("true", url.queryParameter("authorsOnly"))
        assertEquals("4.5", url.queryParameter("minRating"))
        assertEquals("10", url.queryParameter("minChapters"))
        assertEquals("500", url.queryParameter("maxChapters"))
    }

    @Test
    fun invalidBoundsAreIgnored() {
        val filters = FilterList(
            RatingFilter().apply { state = "5.1" },
            ChapterBound(FilterLabel.MIN_CHAPTERS, "minChapters").apply { state = "-1" },
            ChapterBound(FilterLabel.MAX_CHAPTERS, "maxChapters").apply { state = "1.5" },
        )

        assertNull(filters.search().query)
    }

    @Test
    fun theTwoTitleOrdersShareTheSameSortKey() {
        val sort = SortFilter()
        val filters = FilterList(sort)

        sort.state = sort.values.indexOf(FilterLabel.ALPHABETICAL.key)
        assertEquals("sortBy=name&sortOrder=asc", filters.search().query)

        sort.state = sort.values.indexOf(FilterLabel.REVERSE_ALPHABETICAL.key)
        assertEquals("sortBy=name&sortOrder=desc", filters.search().query)

        sort.state = sort.values.indexOf(FilterLabel.MOST_CHAPTERS.key)
        assertEquals("sortBy=chapters&sortOrder=desc", filters.search().query)
    }
}
