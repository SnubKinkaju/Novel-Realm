package com.novelrealm.mobile.core.data.library.refresh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryUpdateRequestStoreTest {

    @Test
    fun oneUpdateAtATimeAsMihonsStartNow() {
        val requests = LibraryUpdateRequestStore()

        assertTrue(requests.request(LibraryUpdateScope.Shelf(4)))
        assertFalse(requests.request(LibraryUpdateScope.Library))
        assertEquals(LibraryUpdateStatus(pending = LibraryUpdateScope.Shelf(4)), requests.state.value)

        requests.started(LibraryUpdateScope.Shelf(4))
        assertFalse(requests.request(LibraryUpdateScope.Library))
        assertEquals(LibraryUpdateStatus(running = LibraryUpdateScope.Shelf(4)), requests.state.value)
    }

    @Test
    fun anUpdateThatEndsIsCountedAndLetsTheNextOneIn() {
        val requests = LibraryUpdateRequestStore()

        requests.started(LibraryUpdateScope.Library)
        requests.finished()

        assertEquals(LibraryUpdateStatus(finished = 1), requests.state.value)
        assertTrue(requests.request(LibraryUpdateScope.Unshelved))
    }
}
