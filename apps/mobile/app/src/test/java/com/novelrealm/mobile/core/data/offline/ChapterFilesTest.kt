package com.novelrealm.mobile.core.data.offline

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.chapterText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChapterFilesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun eachChapterIsAFileInTheFolderOfItsNovel() {
        val root = folder.newFolder("downloads")
        val files = ChapterFiles(root, json)

        files.writeChapter(chapterText(chapterResponse(12L, 3L, 2), "Texte"))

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

        files.writeChapter(chapterText(chapterResponse(12L, 3L, 2), ""))
        files.writeChapter(chapterText(chapterResponse(12L, 3L, 2), "Autre"))

        assertEquals(listOf("12.json"), files.novelFolder(3L).list()?.toList())
        assertEquals("Autre", files.readChapter(3L, 12L)?.content)
    }

    @Test
    fun theFilesOfAnAppFromBeforeTheEditionsStillRead() {
        val files = ChapterFiles(folder.newFolder("downloads"), json)

        files.writeNovel(novelDetailResponse(3L))
        files.writeList(3L, listOf(chapterResponse(10L, 3L, 1)))
        forget(files.novelFolder(3L).resolve("novel.meta"), "editions")
        forget(files.novelFolder(3L).resolve("chapters.meta"), "editionId", "address")

        val chapter = files.readList(3L).single()

        assertEquals(emptyList<Any>(), files.readNovel(3L)?.editions)
        assertEquals(10L, chapter.id)
        assertEquals(3L, chapter.editionId)
        assertNull(chapter.address)
    }

    @Test
    fun aChapterDownloadedAsTheServerSentItReadsAsItsText() {
        val files = ChapterFiles(folder.newFolder("downloads"), json)
        val legacy = chapterDetailResponse(chapterResponse(12L, 3L, 2, "La vigie"), "Texte\r\n\u00a0d’avant ")

        files.chapterFile(3L, 12L).apply { parentFile?.mkdirs() }
            .writeText(json.encodeToString(ChapterDetailResponse.serializer(), legacy))

        val chapter = files.readChapter(3L, 12L)

        assertEquals(legacy.content, chapter?.content)
        assertEquals("La vigie", chapter?.title)
        assertEquals(3L, files.readSummary(3L, 12L)?.editionId)
        assertNull(chapter?.address)
    }

    @Test
    fun aChapterReadFromItsSiteKeepsItsEditionAndItsAddress() {
        val files = ChapterFiles(folder.newFolder("downloads"), json)
        val listed = chapterResponse(12L, 3L, 2).copy(editionId = 9L, address = "/novels/la-vigie/2")

        files.writeChapter(chapterText(listed, "Texte"))

        assertEquals(listed, files.readSummary(3L, 12L))
    }

    /** Rewrites [file] without [fields], in its object or in each object of its list, as an older app wrote it. */
    private fun forget(file: File, vararg fields: String) {
        fun JsonElement.without(): JsonElement = when (this) {
            is JsonObject -> JsonObject(filterKeys { it !in fields })
            is JsonArray -> JsonArray(map { it.without() })
            else -> this
        }

        file.writeText(json.parseToJsonElement(file.readText()).without().toString())
    }
}
