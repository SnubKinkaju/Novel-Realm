package com.novelrealm.mobile.core.data.library.refresh

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibraryUpdateSettingsTest {

    @Test
    fun theAutomaticUpdateIsOffUntilChosenAndThenOnWiFiOnly() {
        val settings = LibraryUpdateSettingsStore(InMemorySharedPreferences()).settings.value

        assertFalse(settings.automatic)
        assertEquals(setOf(DeviceRestriction.ONLY_ON_WIFI), settings.deviceRestrictions)
        assertEquals(EntryRestriction.entries.toSet(), settings.entryRestrictions)
    }

    @Test
    fun theSettingsAreReadBackAsWritten() {
        val storage = InMemorySharedPreferences()
        val chosen = LibraryUpdateSettings(intervalHours = 12, deviceRestrictions = setOf(DeviceRestriction.CHARGING),
            entryRestrictions = setOf(EntryRestriction.COMPLETED), refreshMetadata = true, chosen = true)
            .withShelves(7L, setOf(1L), setOf(0L))

        LibraryUpdateSettingsStore(storage).update { chosen }

        assertEquals(chosen, LibraryUpdateSettingsStore(storage).settings.value)
    }

    @Test
    fun theShelvesOfOneMemberLeaveThoseOfTheOthers() {
        val settings = LibraryUpdateSettings().withShelves(7L, setOf(1L), setOf(2L))
            .withShelves(8L, setOf(3L), emptySet()).withShelves(7L, setOf(4L), emptySet())

        assertEquals(listOf(setOf(4L), emptySet(), setOf(3L)),
            listOf(settings.included(7L), settings.excluded(7L), settings.included(8L)))
    }
}
