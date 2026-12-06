package com.novelrealm.mobile.core.data.session

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class InstallationStoreTest {

    @Test
    fun theIdIsDrawnOnceAndKeptAcrossLaunches() {
        val storage = InMemorySharedPreferences()

        val first = InstallationStore { storage }.id()

        assertEquals(first, InstallationStore { storage }.id())
    }

    @Test
    fun twoInstallationsDrawDifferentIds() {
        val phone = InstallationStore { InMemorySharedPreferences() }
        val tablet = InstallationStore { InMemorySharedPreferences() }

        assertNotEquals(phone.id(), tablet.id())
    }
}
