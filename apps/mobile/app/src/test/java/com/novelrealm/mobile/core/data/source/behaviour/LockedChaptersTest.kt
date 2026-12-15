package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.novel.SChapter
import org.jsoup.Jsoup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val ROWS = Jsoup.parse(
    """
    <ul>
      <li class="wp-manga-chapter premium-block"><a href="/c/2/">2</a></li>
      <li class="wp-manga-chapter"><a href="/c/1/">1</a></li>
    </ul>
    """,
)

class LockedChaptersTest {

    private val rule = LockedChapterRule(rowSelector = ".premium-block", mode = LockedMode.MARK)

    @Test
    fun aLinkToNowhereHasNoAddress() {
        assertTrue(rule.hasNoAddress(" #"))
        assertTrue(rule.hasNoAddress("javascript:void(0)"))
        assertFalse(rule.hasNoAddress("https://site.test/c/1/"))
    }

    @Test
    fun aRowLocksWhenItMatchesTheSelector() {
        val rows = ROWS.select("li")

        assertTrue(rule.locks(rows[0]))
        assertFalse(rule.locks(rows[1]))
        assertFalse(LockedChapterRule().locks(rows[0]))
    }

    @Test
    fun aMarkedChapterReadsAsLocked() {
        val chapter = SChapter(url = "/c/2/", name = "2")

        assertFalse(chapter.isLocked)
        assertTrue(chapter.markedLocked().isLocked)
    }
}
