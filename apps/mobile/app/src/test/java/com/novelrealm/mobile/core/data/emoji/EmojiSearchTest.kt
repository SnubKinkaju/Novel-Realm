package com.novelrealm.mobile.core.data.emoji

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Searches the catalog the app ships, so that the French names of Unicode stay findable. */
class EmojiSearchTest {

    private val catalog = File("src/main/assets/emoji/emoji.tsv").useLines { lines ->
        EmojiCatalog.parse(lines) { true }
    }

    private val search = EmojiSearch(catalog)

    private fun found(query: String, frequent: List<String> = emptyList()) =
        search.search(query, frequent).entries.map { it.emoji }

    @Test
    fun findsByFrenchWordsIgnoringCaseAndAccents() {
        assertTrue("😂" in found("rire"))
        assertTrue("❤️" in found("COEUR"))
        assertEquals(setOf("👍", "👎"), found("pouce").take(2).toSet())
        assertEquals("🔥", found("feu").first())
    }

    @Test
    fun findsByEnglishName() {
        assertEquals("🔥", found("fire").first())
    }

    @Test
    fun aPastedEmojiFindsItselfFirst() {
        assertEquals("👍", found("👍🏽").first())
    }

    @Test
    fun theReaderFrequentEmojiComeFirstAmongEqualMatches() {
        assertEquals("👎", found("pouce").first())
        assertEquals("🤏", found("pouce", frequent = listOf("🤏")).first())
    }

    @Test
    fun aBlankQueryFindsNothing() {
        assertEquals(emptyList<String>(), found("   "))
    }
}
