package com.novelrealm.mobile.ui.explore.filters

import com.novelrealm.mobile.data.remote.dto.catalog.NovelFiltersDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FANTASY_ID = 3L
private const val ROMANCE_ID = 4L

class ExploreFiltersTest {

    @Test
    fun theDefaultCatalogueIsNotFiltered() {
        assertFalse(ExploreFilters().isActive)
        assertFalse(ExploreFilters(query = "   ").isActive)
    }

    @Test
    fun anyChoiceAwayFromTheDefaultIsAFilter() {
        assertTrue(ExploreFilters(query = "dune").isActive)
        assertTrue(ExploreFilters(genreId = FANTASY_ID).isActive)
        assertTrue(ExploreFilters(sort = ExploreSort.RATING).isActive)
        assertTrue(ExploreFilters(status = ExploreStatus.ONGOING).isActive)
    }

    @Test
    fun choosingTheSelectedGenreAgainClearsIt() {
        val fantasy = ExploreFilters().withGenreToggled(FANTASY_ID)

        assertEquals(FANTASY_ID, fantasy.genreId)
        assertEquals(ROMANCE_ID, fantasy.withGenreToggled(ROMANCE_ID).genreId)
        assertNull(fantasy.withGenreToggled(FANTASY_ID).genreId)
    }

    @Test
    fun theRequestCarriesTheIdsTheServerExpects() {
        val filters = ExploreFilters(
            query = "dune",
            genreId = FANTASY_ID,
            sort = ExploreSort.POPULARITY,
            status = ExploreStatus.COMPLETED,
        )

        assertEquals(
            NovelFiltersDto(query = "dune", genreId = FANTASY_ID, status = "COMPLETED", sort = "popularity"),
            filters.toRequest(),
        )

        assertNull(ExploreFilters().toRequest().status)
    }
}
