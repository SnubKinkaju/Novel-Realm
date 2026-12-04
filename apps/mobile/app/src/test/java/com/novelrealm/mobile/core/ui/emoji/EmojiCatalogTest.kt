package com.novelrealm.mobile.core.ui.emoji

import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiCatalogTest {

    @Test
    fun searchFindsEmojisByKeywordIgnoringCaseAndAccents() {
        assertEquals(listOf("⚡"), EmojiCatalog.search("ÉCLAIR"))
        assertEquals(listOf("😂", "🤣", "💀"), EmojiCatalog.search("  MDR "))
    }

    @Test
    fun searchFindsAPastedGlyph() {
        assertEquals(listOf("🐍"), EmojiCatalog.search("🐍"))
    }

    @Test
    fun searchFindsNothingForABlankOrUnknownQuery() {
        assertEquals(emptyList<String>(), EmojiCatalog.search("   "))
        assertEquals(emptyList<String>(), EmojiCatalog.search("xylophone"))
    }

    @Test
    fun searchListsEachEmojiOnceInCatalogOrder() {
        assertEquals(listOf("🥰", "😍", "❤️"), EmojiCatalog.search("coeur"))
    }
}
