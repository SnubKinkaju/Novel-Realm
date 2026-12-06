package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChapterFilesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun eachChapterIsAFileInTheFolderOfItsNovel() {
        val root = folder.newFolder("downloads")
        val files = ChapterFiles(root, json)

        files.writeChapter(chapterDetailResponse(chapterResponse(12L, 3L, 2), "Texte"))

        assertEquals(root.resolve("3/12.json"), files.chapterFile(3L, 12L))
        assertEquals("Texte", files.readChapter(3L, 12L)?.content)
        assertEquals(mapOf(3L to setOf(12L)), files.scan())
    }

    @Test
    fun theListOfANovelReadsInTheOrderOfTheNumbersOfItsChapters() {
        val files = ChapterFiles(folder.newFolder("downloads"), json)

        files.writeList(3L, listOf(chapterResponse(20L, 3L, 2), chapterResponse(10L, 3L, 1)))

        assertEquals(listOf(10L, 20L), files.readList(3L).map { it.id })
    }

    @Test
    fun aWriteLeavesNoPartialFileBehind() {
        val files = ChapterFiles(folder.newFolder("downloads"), json)

        files.writeChapter(chapterDetailResponse(chapterResponse(12L, 3L, 2)))
        files.writeChapter(chapterDetailResponse(chapterResponse(12L, 3L, 2), "Autre"))

        assertEquals(listOf("12.json"), files.novelFolder(3L).list()?.toList())
        assertEquals("Autre", files.readChapter(3L, 12L)?.content)
    }
}
