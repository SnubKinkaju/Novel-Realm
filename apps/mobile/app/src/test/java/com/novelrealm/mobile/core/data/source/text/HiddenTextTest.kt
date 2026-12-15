package com.novelrealm.mobile.core.data.source.text

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenTextTest {

    @Test
    fun eachTrickOfAnInlineStyleHides() {
        assertTrue(hidesElement("display: none"))
        assertTrue(hidesElement("color:red;VISIBILITY:hidden"))
        assertTrue(hidesElement("font-size:0px;"))
        assertTrue(hidesElement("opacity: 0.0 !important"))
        assertTrue(hidesElement("position: fixed; opacity: 0"))
    }

    @Test
    fun aVisibleStyleDoesNotHide() {
        assertFalse(hidesElement("display: block; font-size: 0.9em"))
        assertFalse(hidesElement("opacity: 0.5"))
        assertFalse(hidesElement("font-size: 10px"))
    }

    @Test
    fun theStylesOfThePageHideWhatTheirWholeSelectorMatches() {
        val page = Jsoup.parse(
            """
            <article>
            <style>
            .decoy, .chapter p.twin { display: none; }
            .dark-mode .light-text { display: none; }
            .chapter .shown { color: #333 }
            </style>
            <div class="chapter">
              <p class="decoy">a</p><p class="twin">b</p><p class="light-text">c</p><p class="shown">d</p>
            </div>
            </article>
            """,
        )

        val chapter = checkNotNull(page.selectFirst(".chapter"))
        val hidden = checkNotNull(hiddenByPageStyles(chapter))

        assertEquals("a b", chapter.select("p").filter { it.`is`(hidden) }.joinToString(" ") { it.text() })
    }

    // The rules of @media hold on some screens only: the one a phone shows may be the one a wide screen hides.
    @Test
    fun theRulesOfAnAtRuleAndTheSelectorsJsoupCannotTestHideNothing() {
        val styles = """
            @media (min-width: 768px) { .mobile-note { display: none } }
            @supports (display: grid) { .grid-note { display: none } }
            p:hover::before { opacity: 0 }
            """
        val chapter = """<div class="chapter"><p class="mobile-note">a</p></div>"""
        val page = Jsoup.parse("<article><style>$styles</style>$chapter</article>")

        assertNull(hiddenByPageStyles(checkNotNull(page.selectFirst(".chapter"))))
    }

    // Royal Road writes the class of its decoy line in a style of the head, named anew on every page.
    @Test
    fun theStylesOfTheHeadHideTooAsRoyalRoadWritesThem() {
        val head = "<head><style>.cjRmYTE4{ display: none; speak: never; }</style></head>"
        val chapter = """<div class="chapter-inner"><p>Text</p><p class="cjRmYTE4">Stolen from Royal Road.</p></div>"""
        val page = Jsoup.parse("<html>$head<body>$chapter</body></html>")

        val body = checkNotNull(page.selectFirst(".chapter-inner"))
        val hidden = checkNotNull(hiddenByPageStyles(body))

        assertEquals(listOf("Stolen from Royal Road."), body.select("p").filter { it.`is`(hidden) }.map { it.text() })
    }
}
