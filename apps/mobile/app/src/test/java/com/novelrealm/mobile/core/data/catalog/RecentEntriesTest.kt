package com.novelrealm.mobile.core.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentEntriesTest {

    @Test
    fun theLeastRecentlyUsedEntryIsDroppedPastTheCapacity() {
        val entries = RecentEntries<Int, String>(2)

        entries.put(1, "un")
        entries.put(2, "deux")
        entries[1]
        entries.put(3, "trois")

        assertEquals("un", entries[1])
        assertNull(entries[2])
        assertEquals("trois", entries[3])
    }

    @Test
    fun clearingForgetsEveryEntry() {
        val entries = RecentEntries<Int, String>(2)

        entries.put(1, "un")
        entries.clear()

        assertNull(entries[1])
    }
}
