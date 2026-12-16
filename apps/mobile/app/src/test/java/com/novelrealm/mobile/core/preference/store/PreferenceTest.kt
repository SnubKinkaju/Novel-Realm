package com.novelrealm.mobile.core.preference.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceTest {

    private val store = InMemoryPreferenceStore()

    @Test
    fun aSetTakesAnItemInAndOutAndAnItemAtATimeToggles() {
        val languages = store.getStringSet("languages", setOf("en"))

        languages += "fr"
        languages += listOf("ja", "ko")
        languages -= "en"

        assertEquals(setOf("fr", "ja", "ko"), languages.get())

        languages.toggle("fr")
        languages.toggle("en")

        assertEquals(setOf("ja", "ko", "en"), languages.get())
    }

    @Test
    fun aSwitchTogglesAndSaysWhereItLanded() {
        val switch = store.getBoolean("switch", false)

        assertTrue(switch.toggle())
        assertFalse(switch.toggle())
    }

    @Test
    fun getAndSetWritesWhatTheBlockMakesOfTheValue() {
        val count = store.getInt("count", 2)

        count.getAndSet { it * 3 }

        assertEquals(6, count.get())
    }

    @Test
    fun theAppStateAndPrivateKeysAreToldApart() {
        val state = Preference.appStateKey("last_used")
        val secret = Preference.privateKey("token")

        assertTrue(Preference.isAppState(state))
        assertFalse(Preference.isAppState("last_used"))
        assertTrue(Preference.isPrivate(secret))
        assertFalse(Preference.isPrivate(state))
    }
}
