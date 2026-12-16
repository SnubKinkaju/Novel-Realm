package com.novelrealm.mobile.core.preference.compose

import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferenceMutableStateTest {

    @Test
    fun theStateShowsThePreferenceAndWritesItWhenSet() = runTest {
        val preference = InMemoryPreferenceStore().getInt("columns", 2)
        val state = preference.asState(CoroutineScope(backgroundScope.coroutineContext +
            UnconfinedTestDispatcher(testScheduler)))

        assertEquals(2, state.value)

        state.value = 4

        assertEquals(4, preference.get())
        assertEquals(4, state.value)

        preference.set(5)

        val (value, write) = state

        assertEquals(5, value)

        write(6)

        assertEquals(6, preference.get())
    }
}
