package com.novelrealm.mobile.feature.library.manage

import com.novelrealm.client.model.ShelfRowResponse
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderableShelvesTest {
    private val shelves = listOf(
        ShelfRowResponse(0, 10, "Fantasy", 0),
        ShelfRowResponse(0, 11, "À relire", 1),
        ShelfRowResponse(0, 12, "Classiques", 2),
        ShelfRowResponse(0, 13, "Voyages", 3),
    )

    @Test
    fun aDroppedShelfTakesThePlaceOfTheShelfThatSatThereBeforeTheDrag() {
        assertEquals(LibraryAction.MoveShelf(10, 12), shelfMove(shelves, from = 0, to = 2))
        assertEquals(LibraryAction.MoveShelf(13, 11), shelfMove(shelves, from = 3, to = 1))
    }

    @Test
    fun aShelfDroppedWhereItStartedOrOutsideTheListSendsNothing() {
        assertNull(shelfMove(shelves, from = 2, to = 2))
        assertNull(shelfMove(shelves, from = 3, to = 4))
    }
}
