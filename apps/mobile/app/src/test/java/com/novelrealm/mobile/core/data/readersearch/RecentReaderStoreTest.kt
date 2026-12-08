package com.novelrealm.mobile.core.data.readersearch

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentReaderStoreTest {
    private fun reader(id: Long) = RecentReader(id, "Lecteur $id", null)

    @Test
    fun aReaderOpenedAgainMovesToTheTopAndTheListKeepsFive() {
        val store = RecentReaderStore(InMemorySharedPreferences(), 1)
        (1L..6L).forEach { store.remember(reader(it)) }

        val recents = store.remember(reader(4))

        assertEquals(listOf(4L, 6L, 5L, 3L, 2L), recents.map { it.id })
    }

    @Test
    fun clearingReturnsTheReadersForTheUndoAndEachAccountKeepsItsOwn() {
        val preferences = InMemorySharedPreferences()
        val store = RecentReaderStore(preferences, 1)
        store.remember(reader(2))
        store.remember(reader(3))

        val cleared = store.clear()

        assertTrue(RecentReaderStore(preferences, 1).read().isEmpty())
        assertEquals(listOf(3L, 2L), store.restore(cleared).map { it.id })
        assertEquals(listOf(3L, 2L), RecentReaderStore(preferences, 1).read().map { it.id })
        assertTrue(RecentReaderStore(preferences, 2).read().isEmpty())
    }
}
