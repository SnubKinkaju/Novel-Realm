package com.novelrealm.mobile.core.data.sitenetwork

import com.novelrealm.mobile.core.sitenetwork.dns.DohProvider
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkSettingsStoreTest {

    private val storage = InMemorySharedPreferences()

    @Test
    fun theSitesResolveWithTheSystemAndSeeTheDefaultUntilTheMemberChooses() {
        assertEquals(NetworkSettings(), NetworkSettingsStore(storage).settings.value)
    }

    @Test
    fun theVerboseLoggingStartsAsTheBuildSaysAndTheMembersChoiceIsKeptAcrossStarts() {
        assertTrue(NetworkSettingsStore(InMemorySharedPreferences(), verboseByDefault = true).settings.value
            .verboseLogging)
        assertFalse(NetworkSettingsStore(storage).settings.value.verboseLogging)

        NetworkSettingsStore(storage, verboseByDefault = true).setVerboseLogging(false)

        assertFalse(NetworkSettingsStore(storage, verboseByDefault = true).settings.value.verboseLogging)
    }

    @Test
    fun theChosenProviderIsKeptAcrossStarts() {
        NetworkSettingsStore(storage).setDoh(DohProvider.QUAD9)

        assertEquals(DohProvider.QUAD9, NetworkSettingsStore(storage).settings.value.doh)

        NetworkSettingsStore(storage).setDoh(null)

        assertEquals(null, NetworkSettingsStore(storage).settings.value.doh)
    }

    @Test
    fun theMembersUserAgentIsKeptTrimmedAndABlankOneBringsTheDefaultBack() {
        val store = NetworkSettingsStore(storage)

        assertTrue(store.setUserAgent("  Member agent "))
        assertEquals("Member agent", NetworkSettingsStore(storage).settings.value.userAgent)
        assertTrue(store.setUserAgent(" "))
        assertEquals(null, store.settings.value.userAgent)
        assertEquals(null, NetworkSettingsStore(storage).settings.value.userAgent)
    }

    @Test
    fun aUserAgentNoHeaderCanCarryIsRefusedAndTheOldOneKept() {
        val store = NetworkSettingsStore(storage)

        store.setUserAgent("Member agent")

        assertFalse(store.setUserAgent("Agent\u0001"))
        assertFalse(store.setUserAgent("Agent é"))
        assertEquals("Member agent", store.settings.value.userAgent)
    }
}
