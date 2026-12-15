package com.novelrealm.mobile.core.data.source.madara

import com.novelrealm.mobile.core.data.source.filter.FilterLabel
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.themeSettingsOf
import com.novelrealm.mobile.core.data.source.themedSite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.FormBody
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val SETTINGS = themeSettingsOf(themedSite("madara", "https://madara.test"))
private val MADARA = SETTINGS.decode(MadaraSettings.serializer())
private val GENRES = listOf(
    SiteGenre("Fantasy", "fantasy", "/manga-genre/fantasy/"),
    SiteGenre("Mystery", "mystery", "/manga-genre/mystery/"),
)

private fun FormBody.fields(): List<Pair<String, String>> = (0 until size).map { name(it) to value(it) }

private fun filled(): FilterList = madaraFilters(SETTINGS.filters, GENRES).also { filters ->
    filters.forEach { filter ->
        when (filter) {
            is TaxonomyFilter -> if (filter.taxonomy == "wp-manga-author") filter.state = "Ada Quill"
            is StatusFilter -> filter.state.take(2).forEach { it.state = true }
            is SortFilter -> filter.state = 3
            is AdultFilter -> filter.state = 1
            is GenreConditionFilter -> filter.state = 1
            is GenreList -> filter.state.forEach { it.state = true }
            else -> Unit
        }
    }
}

class MadaraFiltersTest {

    @Test
    fun theGenresAreTheLinksToTheGenresOfTheArchive() {
        val genres = siteGenresOf(Jsoup.parse(recorded("madara/archive.html"), "https://madara.test/manga/"), MADARA)

        assertEquals(GENRES, genres)
    }

    @Test
    fun theFiltersAreThoseOfKeiyoushiLabelledByTheirKeys() {
        val filters = madaraFilters(SETTINGS.filters, GENRES)

        val names = listOf("author", "artist", "year", "status", "sort", "adult")
        val genreNames = listOf("", FilterLabel.GENRES_HINT.key, "genre_condition", "genres")

        assertEquals(names + genreNames, filters.map { it.name })
        assertEquals(
            listOf("sort_relevance", "sort_updated"),
            filters.filterIsInstance<SortFilter>().single().values.take(2),
        )
    }

    @Test
    fun withoutGenresTheGenreFiltersAreLeftOut() {
        assertEquals(6, madaraFilters(SETTINGS.filters, emptyList()).size)
    }

    @Test
    fun theFiltersAreWrittenAsTheQueryOfWpManga() {
        val form = FormBody.Builder().apply { addMadaraFilters(filled(), firstMetaIndex = 1) }.build()

        assertEquals(
            listOf(
                "vars[tax_query][0][taxonomy]" to "wp-manga-author",
                "vars[tax_query][0][field]" to "name",
                "vars[tax_query][0][terms]" to "Ada Quill",
                "vars[meta_query][1][key]" to "_wp_manga_status",
                "vars[meta_query][1][compare]" to "IN",
                "vars[meta_query][1][value][0]" to "end",
                "vars[meta_query][1][value][1]" to "on-going",
                "vars[meta_query][query_average_reviews][key]" to "_manga_avarage_reviews",
                "vars[meta_query][query_average_reviews][compare]" to "EXISTS",
                "vars[meta_query][query_total_reviews][key]" to "_manga_total_votes",
                "vars[meta_query][query_total_reviews][compare]" to "EXISTS",
                "vars[orderby][query_average_reviews]" to "DESC",
                "vars[orderby][query_total_reviews]" to "DESC",
                "vars[meta_query][2][key]" to "manga_adult_content",
                "vars[meta_query][2][compare]" to "not exists",
                "vars[tax_query][1][operator]" to "AND",
                "vars[tax_query][1][taxonomy]" to "wp-manga-genre",
                "vars[tax_query][1][field]" to "slug",
                "vars[tax_query][1][terms][0]" to "fantasy",
                "vars[tax_query][1][terms][1]" to "mystery",
            ),
            form.fields(),
        )
    }

    @Test
    fun theFiltersLeftAloneWriteNothing() {
        val form = FormBody.Builder().apply { addMadaraFilters(madaraFilters(SETTINGS.filters, GENRES), 0) }.build()

        assertEquals(emptyList<Pair<String, String>>(), form.fields())
    }

    @Test
    fun theArchivePagesFilterByOneGenre() {
        val filters = madaraNoAjaxFilters(SETTINGS.filters, GENRES)
        val genre = filters.filterIsInstance<SingleGenreFilter>().single()

        assertNull(genre.genre())

        genre.state = 2

        assertEquals(listOf(FilterLabel.ANY.key, "Fantasy", "Mystery"), genre.values.toList())
        assertEquals("/manga-genre/mystery/", genre.genre()?.path)
        assertEquals(2, filters.size)
    }

    @Test
    fun theGenresKeptReadBack() {
        assertEquals(GENRES, siteGenres(GENRES.toJson()))
        assertEquals(emptyList<SiteGenre>(), siteGenres(null))
    }

    @Test(expected = IllegalArgumentException::class)
    fun keptDataThatIsNoListOfGenresIsRefused() {
        siteGenres(Json.decodeFromString(JsonElement.serializer(), """{"genres": 3}"""))
    }
}
