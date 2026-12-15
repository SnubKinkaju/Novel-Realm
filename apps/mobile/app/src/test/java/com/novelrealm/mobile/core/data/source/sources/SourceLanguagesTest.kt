package com.novelrealm.mobile.core.data.source.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceLanguagesTest {

    @Test
    fun theSitesOfSeveralLanguagesComeFirstThenTheLanguagesByTheirOwnName() {
        val sorted = listOf("fr", "en", SourceLanguages.MULTI, "de").sortedWith(SourceLanguages.order)

        assertEquals(listOf(SourceLanguages.MULTI, "de", "en", "fr"), sorted)
    }

    @Test
    fun aLanguageIsNamedInItselfAndChineseByItsScript() {
        assertEquals("Français", SourceLanguages.displayName("fr"))
        assertEquals("English", SourceLanguages.displayName("en"))
        assertEquals(SourceLanguages.displayName("zh-Hans"), SourceLanguages.displayName("zh-CN"))
    }
}
