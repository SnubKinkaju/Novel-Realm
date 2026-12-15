package com.novelrealm.mobile.core.data.source.text

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.select.Selector
import org.junit.Assert.assertEquals
import org.junit.Test

private fun body(html: String): Element = checkNotNull(Jsoup.parse(html).selectFirst(".body"))

class ChapterCleanerTest {

    private val cleaner = ChapterCleaner(CleanupRules())

    @Test
    fun whatHoldsNoTextOfTheChapterIsTakenOut() {
        val chapter = body(
            """
            <div class="body">
              <!-- a comment -->
              <p>Kept.</p>
              <script>track()</script><ins class="adsbygoogle">Ad</ins><div class="code-block">Ad block</div>
              <div class="ad-slot-top">Ad</div><div class="header-ad-banner">Banner kept</div>
              <p hidden>Hidden</p><p aria-hidden="true">Hidden too</p><span class="sr-only">Screen reader</span>
              <p class="watermark">Watermark</p><div class="sharedaddy">Share</div>
            </div>
            """,
        )

        cleaner.clean(chapter)

        assertEquals("Kept. Banner kept", chapter.text())
        assertEquals(0, chapter.childNodes().count { it.nodeName() == "#comment" })
    }

    @Test
    fun theTextHiddenByAStyleIsTakenOut() {
        val chapter = body(
            """
            <article>
            <style>.body .twin { display: none }</style>
            <div class="body">
              <p>One <span style="display:none">decoy</span>two.</p>
              <p class="twin">Twin decoy</p>
              <p class="note">Three.</p>
            </div>
            </article>
            """,
        )

        cleaner.clean(chapter)

        assertEquals("One two. Three.", chapter.text())
    }

    @Test
    fun theBodyStaysWhateverItMatches() {
        val styles = "<style>.body { display: none }</style>"
        val text = """<div class="body ad-wrapper" style="display:none"><p>The text.</p></div>"""
        val chapter = body("<article>$styles$text</article>")

        cleaner.clean(chapter)

        assertEquals("The text.", chapter.text())
    }

    // A selector of a site may name what sits around the body, such as the box of the chapter.
    @Test
    fun aSelectorCountsWhatSurroundsTheBody() {
        val chapter = body("""<div class="box"><div class="body"><p>Text</p><p class="note">Note</p></div></div>""")

        ChapterCleaner(CleanupRules(removeAds = listOf(".box .note"))).clean(chapter)

        assertEquals("Text", chapter.text())
    }

    @Test
    fun aRuleOffLeavesWhatItWouldTakeOut() {
        val chapter = body("""<div class="body"><p style="opacity:0">Faded</p><p>Text</p></div>""")

        ChapterCleaner(CleanupRules(hiddenInlineStyles = false)).clean(chapter)

        assertEquals("Faded Text", chapter.text())
    }

    @Test(expected = Selector.SelectorParseException::class)
    fun aSelectorThatDoesNotParseFailsWhenTheCleanerIsBuilt() {
        ChapterCleaner(CleanupRules(removeAds = listOf("div[")))
    }
}
