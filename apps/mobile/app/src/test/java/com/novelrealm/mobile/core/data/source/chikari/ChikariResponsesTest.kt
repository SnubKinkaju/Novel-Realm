package com.novelrealm.mobile.core.data.source.chikari

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Chapters as the site lists them, newest first: each its site's number and its title. */
private fun entries(vararg chapters: Pair<Int, String>) = chapters.map { (number, title) ->
    ChapterEntry(JsonPrimitive(number), title)
}

class ChikariResponsesTest {

    private val list = ChikariChapterList("tale")

    @Test
    fun aPrologueAloneOnTheLastPageIsChapterZero() {
        val first = list.page(entries(3 to "Chapter 2", 2 to "Chapter 1"))
        val last = list.page(entries(1 to "Prologue")) + list.end()

        assertEquals(listOf(2f, 1f), first.map { it.chapterNumber })
        assertEquals(listOf("/novels/tale/1" to 0f), last.map { it.url to it.chapterNumber })
    }

    @Test
    fun aChapterWithoutANumberBeforeANumberedOneOfTheNextPageKeepsTheSitesNumberAndItsPlace() {
        val first = list.page(entries(4 to "Chapter 4", 3 to "Chapter 3", 2 to "Interlude"))
        val last = list.page(entries(1 to "Chapter 1")) + list.end()

        assertEquals(listOf("Chapter 4" to 4f, "Chapter 3" to 3f), first.map { it.name to it.chapterNumber })
        assertEquals(listOf("Interlude" to 2f, "Chapter 1" to 1f), last.map { it.name to it.chapterNumber })
    }

    @Test
    fun aListWhoseTitlesNumberNoChapterKeepsTheSitesNumbers() {
        val chapters = list.page(entries(2 to "Epilogue", 1 to "Prologue")) + list.end()

        assertEquals(listOf(2f, 1f), chapters.map { it.chapterNumber })
    }
}
