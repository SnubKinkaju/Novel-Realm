package com.novelrealm.mobile.feature.profile.ownshelf

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.novel.LibraryNovel
import com.novelrealm.mobile.core.database.networkNovel
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

private val DEFAULT = Category(Category.UNCATEGORIZED_ID, "", "", 0, 0)
private val SUMMER = Category(1, "uuid-1", "Summer", 2, 0)
private val WINTER = Category(2, "uuid-2", "Winter", 1, 0)

class OwnShelvesViewModelTest {

    private fun novel(id: Long, categories: List<Long>, addedAt: Long) = LibraryNovel(
        networkNovel("Novel $id").copy(id = id, thumbnailUrl = "https://site.example.org/$id.jpg",
            favoriteAt = Instant.fromEpochSeconds(addedAt)),
        categories, 0, 0, 0, null, null, null)

    @Test
    fun theShelvesAreTheCategoriesInTheMembersOrderWithTheirLastAddedCovers() {
        val favorites = (1L..6L).map { novel(it, listOf(1), addedAt = it) } + novel(7, listOf(1, 2), addedAt = 0)

        val shelves = ownShelves(listOf(DEFAULT, SUMMER, WINTER), favorites)

        assertEquals(listOf("Winter", "Summer"), shelves.map { it.name })
        assertEquals(listOf(1, 7), shelves.map { it.novelCount })
        assertEquals(listOf(6L, 5L, 4L, 3L), shelves[1].covers.map { it.novelId })
        assertEquals("https://site.example.org/6.jpg", shelves[1].covers.first().cover?.url)
    }

    @Test
    fun theDefaultCategoryShowsUnnamedOnlyWhileItHoldsANovel() {
        val shelves = ownShelves(listOf(DEFAULT, SUMMER), listOf(novel(1, listOf(0), addedAt = 1)))

        assertEquals(listOf(null, "Summer"), shelves.map { it.name })
        assertEquals(listOf(1, 0), shelves.map { it.novelCount })
        assertEquals("https://site.example.org/1.jpg", shelves.first().covers.single().cover?.url)
    }
}
