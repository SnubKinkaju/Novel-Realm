package com.novelrealm.mobile.core.designsystem.theme

import com.novelrealm.mobile.core.data.preferences.AccentId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ColorsTest {

    @Test
    fun everyAccentThePreferencesStoreHasItsOwnPalette() {
        val palettes = AccentId.entries.map { AccentPalette.named(it.id) }

        assertEquals(AccentId.entries.size, palettes.toSet().size)
    }

    @Test
    fun theDefaultAccentOfThePreferencesIsTheDefaultPalette() {
        assertSame(AccentPalette.Default, AccentPalette.named(AccentId.DEFAULT.id))
    }

    @Test
    fun anUnknownAccentFallsBackToTheDefaultPalette() {
        assertSame(AccentPalette.Default, AccentPalette.named("teal"))
    }

    @Test
    fun eachAccentKeepsTheShadesOfItsName() {
        assertEquals(AccentPalette.Crimson, AccentPalette.named(AccentId.CRIMSON.id))
        assertEquals(AccentPalette.Ember, AccentPalette.named(AccentId.EMBER.id))
        assertEquals(AccentPalette.Amber, AccentPalette.named(AccentId.AMBER.id))
        assertEquals(AccentPalette.Emerald, AccentPalette.named(AccentId.EMERALD.id))
        assertEquals(AccentPalette.Azure, AccentPalette.named(AccentId.AZURE.id))
        assertEquals(AccentPalette.Violet, AccentPalette.named(AccentId.VIOLET.id))
    }
}
