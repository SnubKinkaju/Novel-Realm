package com.novelrealm.mobile.core.data.source.text

import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private const val URL = "https://site.test/novel/chapter-1/"

/** A paragraph of [length] characters. */
private fun paragraph(length: Int, letter: Char = 'a'): String = "<p>${letter.toString().repeat(length)}</p>"

class ChapterBodyReaderTest {

    private val reader = ChapterBodyReader(
        ChapterTextRules(bodySelectors = listOf(".text-left", ".reading-content"), lockedSelector = ".login-required"),
    )

    @Test
    fun theFirstSelectorThatStillHoldsTextOnceCleanedIsTheBody() {
        val empty = """<div class="text-left"><script>x()</script></div>"""
        val body = """<div class="reading-content">${paragraph(120)}${paragraph(90, 'b')}</div>"""
        val page = Jsoup.parse(empty + body, URL)

        assertEquals("a".repeat(120) + "\n" + "b".repeat(90), reader.read(page, URL))
    }

    @Test
    fun aShortTextWithAnImageIsAChapter() {
        val page = Jsoup.parse("""<div class="text-left"><p>Map:</p><img data-src="/map.jpg"></div>""", URL)

        assertEquals("Map:", reader.read(page, URL))
    }

    @Test
    fun aShortTextWithoutImageIsTooShort() {
        val page = Jsoup.parse("""<div class="text-left"><p>Just a moment...</p></div>""", URL)

        val error = assertThrows(ChapterTextException.TooShort::class.java) { reader.read(page, URL) }

        assertEquals(16, error.length)
    }

    @Test
    fun aBodyOfImagesAloneIsMadeOfImages() {
        val images = """<img src="/page-1.jpg"><img src="/page-2.jpg">"""
        val page = Jsoup.parse("""<div class="reading-content">$images</div>""", URL)

        assertThrows(ChapterTextException.ImagesOnly::class.java) { reader.read(page, URL) }
    }

    @Test
    fun aPageWithoutBodyIsMissingItsText() {
        val page = Jsoup.parse("""<div class="entry">${paragraph(300)}</div>""", URL)

        assertThrows(ChapterTextException.Missing::class.java) { reader.read(page, URL) }
    }

    @Test
    fun aPageThatAsksToLogInIsALockedChapter() {
        val notice = """<div class="login-required"><p>Log in</p></div>"""
        val page = Jsoup.parse("""<div class="reading-content">$notice</div>""", URL)

        assertThrows(ChapterTextException.Locked::class.java) { reader.read(page, URL) }
    }

    @Test
    fun theDecoyClassesTheStylesBesideTheChapterHideAreNotRead() {
        val style = "<style>.text-left .k9 { display: none }</style>"
        val chapter = """<div class="text-left">${paragraph(210)}<p class="k9">decoy</p></div>"""
        val page = Jsoup.parse("<article>$style$chapter</article>", URL)

        assertEquals("a".repeat(210), reader.read(page, URL))
    }

    // A lock notice or a teaser can be as long as a chapter: the mark of the lock decides, not the length.
    @Test
    fun aLockedPageIsALockedChapterHoweverLongItsTeaser() {
        val notice = """<div class="login-required"><p>Log in</p></div>"""
        val page = Jsoup.parse("""<div class="reading-content">${paragraph(300)}$notice</div>""", URL)

        assertThrows(ChapterTextException.Locked::class.java) { reader.read(page, URL) }
    }

    @Test
    fun aFirstBodyTooShortGivesWayToTheNextThatHoldsTheChapter() {
        val heading = """<div class="text-left"><h3>Chapter 12</h3></div>"""
        val page = Jsoup.parse("""<div class="reading-content">$heading${paragraph(250)}</div>""", URL)

        assertEquals("Chapter 12\n" + "a".repeat(250), reader.read(page, URL))
    }

    // Each body is cleaned in place: one left as it was shows the reading stopped at the first that holds the text.
    @Test
    fun theBodiesAfterTheChapterAreNeverCleaned() {
        val chapter = """<div class="text-left">${paragraph(250)}</div>"""
        val page = Jsoup.parse("""<div class="reading-content">$chapter<script>x()</script></div>""", URL)

        reader.read(page, URL)

        assertEquals(1, page.select(".reading-content > script").size)
    }
}
