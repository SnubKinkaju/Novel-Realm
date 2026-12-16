package com.novelrealm.mobile.core.preference.store

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryPreferenceStoreTest {

    @Test
    fun twoHoldersOfAKeyShareItsValueAsOverAFile() {
        val store = InMemoryPreferenceStore()
        val first = store.getInt("count", 1)

        first.set(5)

        assertEquals(5, store.getInt("count", 1).get())
        assertEquals(mapOf("count" to 5), store.getAll())
    }

    @Test
    fun theInitialPreferencesAreSetAndADeleteBringsBackTheDefault() {
        val store = InMemoryPreferenceStore(
            sequenceOf(InMemoryPreferenceStore.InMemoryPreference("name", "Lia", "anonymous")),
        )

        val name = store.getString("name", "anonymous")

        assertTrue(name.isSet())
        assertEquals("Lia", name.get())

        name.delete()

        assertFalse(name.isSet())
        assertEquals("anonymous", name.get())
        assertEquals(emptyMap<String, Any>(), store.getAll())
    }

    @Test
    fun theChangesStartWithTheValueAndFollowEachWrite() = runTest {
        val count = InMemoryPreferenceStore().getLong("count", 0)
        val seen = mutableListOf<Long>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { count.changes().collect(seen::add) }
        count.set(2)
        count.set(3)

        assertEquals(listOf(0L, 2L, 3L), seen)
        assertEquals(3L, count.stateIn(backgroundScope).value)
    }
}
