package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.behaviour.LockedChapterRule
import com.novelrealm.mobile.core.data.source.behaviour.LockedMode
import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.ChapterDateFormat
import com.novelrealm.mobile.core.data.source.theme.ChapterDateReader
import com.novelrealm.mobile.core.data.source.theme.RelativeDateWords
import java.time.LocalDate
import java.time.ZoneOffset
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val PAGE = Jsoup.parse(recorded("madara/novel.html"), "https://madara.test/manga/the-lantern-keeper/")
private val DATES = ChapterDateReader(ChapterDateFormat(), RelativeDateWords())
private val PREMIUM = LockedChapterRule(rowSelector = ".premium-block", mode = LockedMode.MARK)

private fun dayOf(date: String): Long = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

class WpMangaChapterRowsTest {

    @Test
    fun eachRowWithAnAddressIsAChapterKeptAtItsPath() {
        val chapters = WpMangaChapterRows(WpMangaChapterRules(locked = PREMIUM), DATES).parse(PAGE)

        assertEquals(
            listOf(4, 3, 2, 1).map { "/manga/the-lantern-keeper/chapter-$it/" },
            chapters.map { it.url },
        )

        assertEquals(listOf("Chapter 4", "Chapter 3", "Chapter 2", "Chapter 1"), chapters.map { it.name })
        assertEquals(dayOf("2024-02-20"), chapters[1].dateUpload)
    }

    @Test
    fun aRowOfAPremiumChapterIsMarkedLockedOrLeftOut() {
        val marked = WpMangaChapterRows(WpMangaChapterRules(locked = PREMIUM), DATES).parse(PAGE)
        val hidden = WpMangaChapterRows(WpMangaChapterRules(locked = PREMIUM.copy(mode = LockedMode.HIDE)), DATES)
            .parse(PAGE)

        assertTrue(marked.first().isLocked)
        assertFalse(marked[1].isLocked)
        assertEquals("Chapter 3", hidden.first().name)
    }

    @Test
    fun aSiteThatListsItsOldestChapterFirstIsTurnedRound() {
        val chapters = WpMangaChapterRows(WpMangaChapterRules(reverse = true), DATES).parse(PAGE)

        assertEquals("Chapter 1", chapters.first().name)
    }

    @Test
    fun theNameComesFromItsSelectorWhenTheSiteHasOne() {
        val page = Jsoup.parse(
            """<li class="wp-manga-chapter"><a href="/c/1/">1</a><span class="title">The Tower</span></li>""",
            "https://madara.test/",
        )

        val chapters = WpMangaChapterRows(WpMangaChapterRules(nameSelector = ".title"), DATES).parse(page)

        assertEquals("The Tower", chapters.single().name)
    }
}
