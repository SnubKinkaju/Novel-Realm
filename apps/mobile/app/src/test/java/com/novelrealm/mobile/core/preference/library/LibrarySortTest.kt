package com.novelrealm.mobile.core.preference.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySortTest {

    @Test
    fun aSortGoesThroughItsNameAndBackAsMihonWritesIt() {
        val sort = LibrarySort(LibrarySort.Type.UnreadCount, LibrarySort.Direction.Descending)

        assertEquals("UNREAD_COUNT,DESCENDING", sort.serialize())
        assertEquals(sort, LibrarySort.deserialize(sort.serialize()))
        assertEquals(LibrarySort.default, LibrarySort.deserialize("garbage"))
    }

    @Test
    fun aSortIsKeptInTheBitsOfAFlagsColumnWithoutTouchingTheOthers() {
        val sort = LibrarySort(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending)
        val flags = 0b1_0000_0000L + sort

        assertEquals(sort, LibrarySort.valueOf(flags))
        assertTrue(LibrarySort.Type.DateAdded in flags)
        assertFalse(LibrarySort.Type.LastRead in flags)
        assertEquals(0b1_0000_0000L, flags and sort.mask.inv())
        assertEquals(LibrarySort.default, LibrarySort.valueOf(null))
    }

    @Test
    fun aDisplayModeGoesThroughItsNameAndAnUnknownOneIsTheCompactGrid() {
        LibraryDisplayMode.values.forEach { assertEquals(it, LibraryDisplayMode.deserialize(it.serialize())) }

        assertEquals(LibraryDisplayMode.CompactGrid, LibraryDisplayMode.deserialize("SPIRAL"))
    }
}
