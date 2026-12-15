package com.novelrealm.mobile.core.data.source.novel

import org.junit.Assert.assertEquals
import org.junit.Test

class SChapterSyncTest {

    private fun synced(name: String, number: Float = -1f, title: String = "Synthetic Saga") =
        listOf(SChapter(url = "/c", name = name, chapterNumber = number)).synced(title).single()

    @Test
    fun aNameKeepsOneSpaceWhereTheSiteWroteANoBreakSpaceOrSeveralSpaces() {
        assertEquals("Chapter 2181 Synthetic Words", synced("Chapter 2181  Synthetic  Words ").name)
    }

    @Test
    fun aPartNamedByItsNumberAloneTakesThatNumberRatherThanNone() {
        val part = synced("31")

        assertEquals("31", part.name)
        assertEquals(31f, part.chapterNumber)
    }

    @Test
    fun theNumberTheSourceGivesStaysWhateverTheName() {
        assertEquals(7f, synced("Chapter 12", number = 7f).chapterNumber)
    }

    @Test
    fun theTitleOfTheNovelBeforeTheNameGoesWithItsSeparatorUnlessItOpensAWordOrIsTheWholeName() {
        assertEquals("Chapter 3", synced("Synthetic Saga - Chapter 3").name)
        assertEquals("Rebirth 4", synced("Rebirth 4", title = "Re").name)
        assertEquals("Synthetic Saga", synced("Synthetic Saga").name)
    }
}
