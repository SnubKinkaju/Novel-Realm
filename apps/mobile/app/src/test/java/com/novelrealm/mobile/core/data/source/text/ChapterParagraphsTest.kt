package com.novelrealm.mobile.core.data.source.text

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Test

private fun body(html: String): Element = checkNotNull(Jsoup.parse(html).selectFirst(".body"))

class ChapterParagraphsTest {

    @Test
    fun eachBlockAndBreakEndsAParagraph() {
        val chapter = body(
            """
            <div class="body">
              <p>First <em>line</em>
                 of text.</p>
              Loose text<br>after a break
              <div><p>Nested</p></div>
              <h3>A heading</h3>
              <ul><li>An item</li></ul>
            </div>
            """,
        )

        val paragraphs = paragraphsOf(chapter, stripInvisible = true, promotional = emptyList())

        assertEquals(
            listOf("First line of text.", "Loose text", "after a break", "Nested", "A heading", "An item"),
            paragraphs,
        )
    }

    @Test
    fun theInvisibleCharactersGoAndTheJoinersStay() {
        val chapter = body(
            "<div class=\"body\"><p>Wa\u200Bter\u00AD\u2060mark\uFEFF</p><p>\uDB40\uDC41tagged</p>" +
                "<p>\u0915\u094D\u200D\u0937</p><p>\u00A0</p></div>",
        )

        val paragraphs = paragraphsOf(chapter, stripInvisible = true, promotional = emptyList())

        assertEquals(listOf("Watermark", "tagged", "\u0915\u094D\u200D\u0937"), paragraphs)
    }

    @Test
    fun aNoBreakSpaceIsASpace() {
        val chapter = body("<div class=\"body\"><p>One\u00A0two</p></div>")

        assertEquals(listOf("One two"), paragraphsOf(chapter, stripInvisible = false, promotional = emptyList()))
    }

    @Test
    fun aPromotionalSentenceOfTheSiteIsTakenOut() {
        val chapter = body("<div class=\"body\"><p>Text. Read more at a.example</p><p>Read more at a.example</p></div>")
        val promotional = listOf(Regex("(?i)read more at \\S+"))

        val paragraphs = paragraphsOf(chapter, stripInvisible = true, promotional = promotional)

        assertEquals(listOf("Text."), paragraphs)
    }
}
