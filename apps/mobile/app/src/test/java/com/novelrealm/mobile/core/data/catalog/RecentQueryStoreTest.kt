package com.novelrealm.mobile.core.data.catalog

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentQueryStoreTest {
    @Test
    fun restartingKeepsOnlyTheActiveMembersCommittedTerms() {
        val preferences = InMemorySharedPreferences()
        val first = RecentQueryStore(preferences, 1)
        preferences.edit().putString("1", """["Marées"]""").putString("2", """["QaVoisin"]""").apply()
        first.remember("Dune")
        first.remember("marées")

        assertEquals(listOf("marées", "Dune"), RecentQueryStore(preferences, 1).read())
        assertEquals(listOf("QaVoisin"), RecentQueryStore(preferences, 2).read())
        assertTrue(RecentQueryStore(preferences, null).read().isEmpty())
    }

    @Test
    fun twoSearchScreensKeepEachOthersRecentQueries() {
        val preferences = InMemorySharedPreferences()
        val first = RecentQueryStore(preferences, 1)
        val second = RecentQueryStore(preferences, 1)
        first.remember("Dune")
        second.remember("Marées")

        assertEquals(listOf("Marées", "Dune"), first.read())
    }

    @Test
    fun repeatedSubmissionsAndBlanksDoNotDisplaceAnotherRecentQuery() {
        val store = RecentQueryStore(InMemorySharedPreferences(), null)
        (1..10).forEach { store.remember("roman $it") }

        assertEquals((10 downTo 3).map { "roman $it" }, store.remember(" "))
        assertEquals("roman 6", store.remember("roman 6").first())
    }
}
