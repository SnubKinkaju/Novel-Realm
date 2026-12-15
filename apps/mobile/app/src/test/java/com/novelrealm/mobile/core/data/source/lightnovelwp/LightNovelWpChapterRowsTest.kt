package com.novelrealm.mobile.core.data.source.lightnovelwp

import com.novelrealm.mobile.core.data.source.behaviour.LockedChapterRule
import com.novelrealm.mobile.core.data.source.behaviour.LockedMode
import com.novelrealm.mobile.core.data.source.behaviour.isLocked
import com.novelrealm.mobile.core.data.source.recorded
import com.novelrealm.mobile.core.data.source.theme.ChapterDateReader
import com.novelrealm.mobile.core.data.source.themeSettingsOf
import com.novelrealm.mobile.core.data.source.themedSite
import java.time.LocalDate
import java.time.ZoneOffset
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TITLE = "The Copper Orchard"

private val PAGE = Jsoup.parse(recorded("lightnovelwp/novel.html"), "https://lnwp.test/series/the-copper-orchard/")
private val SETTINGS = themeSettingsOf(themedSite("lightnovelwp", "https://lnwp.test"))
private val RULES = SETTINGS.decode(LightNovelWpSettings.serializer()).chapters
private val DATES = ChapterDateReader(RULES.date, SETTINGS.vocabulary.relativeDates)

private fun dayOf(date: String): Long = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

class LightNovelWpChapterRowsTest {

    @Test
    fun eachRowIsAChapterNamedWithoutTheNameOfItsNovel() {
        val chapters = LightNovelWpChapterRows(RULES, DATES).parse(PAGE, TITLE)

        assertEquals(listOf("Chapter 4 - Roots", "Chapter 3 - Bark", "Chapter 2.5", "Seed"), chapters.map { it.name })
        assertEquals(listOf(4f, 3f, 2.5f, 1f), chapters.map { it.chapterNumber })
        assertEquals("/the-copper-orchard-chapter-3/", chapters[1].url)
        assertEquals(dayOf("2024-02-20"), chapters[1].dateUpload)
    }

    @Test
    fun aPaidChapterIsMarkedLockedAndAFreeOneIsNot() {
        val chapters = LightNovelWpChapterRows(RULES, DATES).parse(PAGE, TITLE)

        assertEquals(listOf(true, false, false, false), chapters.map { it.isLocked })
    }

    @Test
    fun aSiteMayLeaveItsPaidChaptersOut() {
        val rules = RULES.copy(locked = LockedChapterRule(mode = LockedMode.HIDE))

        val chapters = LightNovelWpChapterRows(rules, DATES).parse(PAGE, TITLE)

        assertEquals(3, chapters.size)
    }

    @Test
    fun aSiteThatListsItsOldestChapterFirstIsTurnedRound() {
        val chapters = LightNovelWpChapterRows(RULES.copy(reverse = true), DATES).parse(PAGE, TITLE)

        assertEquals("Seed", chapters.first().name)
    }

    // Mihon reads the number after "ch." once the volume is out: "Vol. 2 Ch. 15" is chapter 15, not 2.
    @Test
    fun theNumberOfAChapterIsReadAsMihonReadsIt() {
        val row = """<a href="https://lnwp.test/x-vol-2-ch-15/"><div class="epl-num">Vol. 2 Ch. 15</div></a>"""
        val page = Jsoup.parse("""<div class="eplister"><ul><li>$row</li></ul></div>""", "https://lnwp.test/series/x/")

        val chapters = LightNovelWpChapterRows(RULES, DATES).parse(page, "X")

        assertEquals(15f, chapters.single().chapterNumber)
    }
}
