package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.recorded
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val PAGE_URL = "https://madara.test/manga/the-lantern-keeper/"

class WpMangaPostsTest {

    @Test
    fun thePostIdIsReadFromTheChapterHolder() {
        assertEquals("101", postIdOf(Jsoup.parse(recorded("madara/novel.html"), PAGE_URL)))
    }

    @Test
    fun eachPlaceOfThePostIdIsTriedInTurn() {
        val rating = Jsoup.parse("""<input class="rating-post-id" value="7">""", PAGE_URL)
        val shortlink = Jsoup.parse("""<link rel="shortlink" href="https://madara.test/?p=8">""", PAGE_URL)
        val readingNav = Jsoup.parse("""<div id="manga-reading-nav-head" data-id="9"></div>""", PAGE_URL)

        assertEquals("7", postIdOf(rating))
        assertEquals("8", postIdOf(shortlink))
        assertEquals("9", postIdOf(readingNav))
    }

    @Test
    fun aPageWithoutPostIdHasNone() {
        assertNull(postIdOf(Jsoup.parse("""<div id="manga-chapters-holder" data-id=""></div>""", PAGE_URL)))
    }

    @Test
    fun thePostUrlAsksWordPressForTheNovelOfTheId() {
        assertEquals("https://madara.test/?post_type=wp-manga&p=101", postUrl("https://madara.test", "101").toString())
    }
}
