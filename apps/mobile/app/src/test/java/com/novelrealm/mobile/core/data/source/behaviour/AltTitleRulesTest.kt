package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.theme.ThemeVocabulary
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

private val PAGE = Jsoup.parse(
    """<div class="alt">Copper Grove; The Copper Orchard | Updating | Orchard of Copper; Copper Grove</div>""",
)

private val VOCABULARY = ThemeVocabulary(placeholders = listOf("Updating"))

class AltTitleRulesTest {

    @Test
    fun theTitlesAreCutWithoutTheTitleItselfNorAPlaceholder() {
        val titles = AltTitleRules(".alt", "[;|]").read(PAGE, "The Copper Orchard", VOCABULARY)

        assertEquals(listOf("Copper Grove", "Orchard of Copper"), titles)
    }

    @Test
    fun withoutASplitTheLineIsOneTitle() {
        val titles = AltTitleRules(".alt").read(PAGE, "Another", ThemeVocabulary())

        assertEquals(1, titles.size)
    }

    @Test
    fun aPageWithoutTheElementOrASiteWithoutTheSelectorHasNone() {
        assertEquals(emptyList<String>(), AltTitleRules(".missing", "[;]").read(PAGE, "A", VOCABULARY))
        assertEquals(emptyList<String>(), AltTitleRules().read(PAGE, "A", VOCABULARY))
    }
}
