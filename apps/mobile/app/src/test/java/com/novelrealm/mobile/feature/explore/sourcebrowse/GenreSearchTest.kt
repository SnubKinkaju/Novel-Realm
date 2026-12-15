package com.novelrealm.mobile.feature.explore.sourcebrowse

import com.novelrealm.mobile.core.data.source.filter.Filter
import com.novelrealm.mobile.core.data.source.filter.FilterList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class Genre(name: String) : Filter.TriState(name)

private class Genres(genres: List<Genre>) : Filter.Group<Genre>("Genres", genres)

private class Tag(name: String) : Filter.CheckBox(name)

private class Tags(tags: List<Tag>) : Filter.Group<Tag>("Tags", tags)

private class Status : Filter.Select<String>("Status", arrayOf("Any", "Ongoing", "Completed"))

class GenreSearchTest {

    @Test
    fun theGenreOfAGroupIsIncludedWhateverItsCase() {
        val genres = Genres(listOf(Genre("Action"), Genre("Fantasy")))

        val chosen = selectGenre(FilterList(genres), "fantasy")

        assertTrue(chosen)
        assertEquals(listOf(Filter.TriState.STATE_IGNORE, Filter.TriState.STATE_INCLUDE), genres.state.map { it.state })
    }

    @Test
    fun aCheckBoxOrASelectionTakesTheGenreToo() {
        val tags = Tags(listOf(Tag("Romance")))
        val status = Status()

        assertTrue(selectGenre(FilterList(tags), "Romance"))
        assertTrue(selectGenre(FilterList(status), "completed"))
        assertTrue(tags.state.single().state)
        assertEquals(2, status.state)
    }

    @Test
    fun aGenreNoFilterNamesIsLeftToTheTextSearch() {
        val genres = Genres(listOf(Genre("Action")))

        assertFalse(selectGenre(FilterList(genres, Filter.Header("Action")), "Horror"))
        assertEquals(Filter.TriState.STATE_IGNORE, genres.state.single().state)
    }
}
