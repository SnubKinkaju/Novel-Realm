package com.novelrealm.mobile.feature.explore.filters

import com.novelrealm.client.model.NovelStatus
import com.novelrealm.mobile.core.data.catalog.NovelFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val FANTASY_ID = 3L
private const val ROMANCE_ID = 4L

class ExploreFilterTest {

    @Test
    fun theDefaultCatalogueIsNotFiltered() {
        assertFalse(ExploreFilter().isActive)
        assertFalse(ExploreFilter(query = "   ").isActive)
    }

    @Test
    fun anyChoiceAwayFromTheDefaultIsAFilter() {
        assertTrue(ExploreFilter(query = "dune").isActive)
        assertTrue(ExploreFilter(genreId = FANTASY_ID).isActive)
        assertTrue(ExploreFilter(sort = ExploreSort.RATING).isActive)
        assertTrue(ExploreFilter(status = ExploreStatus.ONGOING).isActive)
    }

    @Test
    fun choosingTheSelectedGenreAgainClearsIt() {
        val fantasy = ExploreFilter().withGenreToggled(FANTASY_ID)

        assertEquals(FANTASY_ID, fantasy.genreId)
        assertEquals(ROMANCE_ID, fantasy.withGenreToggled(ROMANCE_ID).genreId)
        assertNull(fantasy.withGenreToggled(FANTASY_ID).genreId)
    }

    @Test
    fun theRequestCarriesTheIdsTheServerExpects() {
        val filters = ExploreFilter(
            query = "dune",
            genreId = FANTASY_ID,
            sort = ExploreSort.POPULARITY,
            status = ExploreStatus.COMPLETED,
        )

        assertEquals(
            NovelFilter(query = "dune", genreId = FANTASY_ID, status = NovelStatus.COMPLETED, sort = "popularity"),
            filters.toRequest(),
        )

        assertNull(ExploreFilter().toRequest().status)
    }
}
