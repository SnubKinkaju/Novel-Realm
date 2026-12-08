package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executors

private const val NOVEL = 3L
private const val THREADS = 8
private const val OTHER_NOVEL = 4L
private const val OTHER_OFFSET = 1_000L

class DownloadedNovelsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    private fun chapter(id: Long, novelId: Long = NOVEL) =
        chapterDetailResponse(chapterResponse(id, novelId, id.toInt()))

    @Test
    fun parallelDownloadsOfOneNovelLoseNoChapterOfItsList() = runBlocking {
        val root = folder.newFolder("downloads")
        val novels = DownloadedNovels(ChapterFiles(root, json))

        Executors.newFixedThreadPool(THREADS).asCoroutineDispatcher().use { threads ->
            (1L..200L).map { id -> launch(threads) { novels.saveChapter(chapter(id)) } }.joinAll()
        }

        novels.flush(NOVEL)

        assertEquals((1L..200L).toList(), ChapterFiles(root, json).readList(NOVEL).map { it.id })
    }

    @Test
    fun aChapterStaysOnTheDeviceWhenTheDiskRefusesItsList() = runTest {
        val root = folder.newFolder("downloads")
        val novels = DownloadedNovels(ChapterFiles(root, json))

        File(root, "$NOVEL/chapters.meta/taken").mkdirs()
        novels.saveChapter(chapter(1L))

        assertFalse(novels.flush(NOVEL))
        assertEquals(listOf(1L), novels.chapters(NOVEL).map { it.id })
        assertEquals(setOf(1L), ChapterFiles(root, json).chapterIds(NOVEL))
    }

    @Test
    fun aListTheProcessDidNotLiveToWriteIsRebuiltFromTheChapterFiles() = runTest {
        val root = folder.newFolder("downloads")

        DownloadedNovels(ChapterFiles(root, json)).run {
            saveChapter(chapter(2L))
            saveChapter(chapter(1L))
        }

        assertEquals(listOf(1L, 2L), DownloadedNovels(ChapterFiles(root, json)).chapters(NOVEL).map { it.id })
        assertEquals(listOf(1L, 2L), ChapterFiles(root, json).readList(NOVEL).map { it.id })
    }

    @Test
    fun aListWrittenByAnEarlierVersionReadsAsItIs() = runTest {
        val root = folder.newFolder("downloads")
        val files = ChapterFiles(root, json)

        files.writeChapter(chapter(1L))
        files.writeList(NOVEL, listOf(chapterResponse(1L, NOVEL, 1, "Le titre de la liste")))

        assertEquals(listOf("Le titre de la liste"), DownloadedNovels(files).chapters(NOVEL).map { it.title })
    }

    @Test
    fun deletingTheLastChapterRemovesTheFolderOfTheNovel() = runTest {
        val files = ChapterFiles(folder.newFolder("downloads"), json)
        val novels = DownloadedNovels(files)

        novels.saveChapter(chapter(12L))
        novels.delete(NOVEL, listOf(12L))

        assertFalse(files.novelFolder(NOVEL).exists())
        assertTrue(novels.chapters(NOVEL).isEmpty())
    }

    @Test
    fun twoNovelsDownloadingTogetherKeepEachItsOwnList() = runBlocking {
        val root = folder.newFolder("downloads")
        val novels = DownloadedNovels(ChapterFiles(root, json))

        Executors.newFixedThreadPool(THREADS).asCoroutineDispatcher().use { threads ->
            (1L..100L).flatMap { id ->
                listOf(launch(threads) { novels.saveChapter(chapter(id)) },
                    launch(threads) { novels.saveChapter(chapter(id + OTHER_OFFSET, OTHER_NOVEL)) })
            }.joinAll()
        }

        novels.flushAll()

        val files = ChapterFiles(root, json)

        assertEquals((1L..100L).toList(), files.readList(NOVEL).map { it.id })
        assertEquals((1L..100L).map { it + OTHER_OFFSET }, files.readList(OTHER_NOVEL).map { it.id })
    }

    @Test
    fun chaptersDeletedWhileOthersDownloadLeaveTheListEqualToTheFiles() = runBlocking {
        val root = folder.newFolder("downloads")
        val novels = DownloadedNovels(ChapterFiles(root, json))

        (1L..100L).forEach { novels.saveChapter(chapter(it)) }
        novels.flush(NOVEL)
        Executors.newFixedThreadPool(THREADS).asCoroutineDispatcher().use { threads ->
            (1L..100L).flatMap { id ->
                listOf(launch(threads) { novels.saveChapter(chapter(id + 100L)) },
                    launch(threads) { novels.delete(NOVEL, listOf(id)) })
            }.joinAll()
        }

        novels.flush(NOVEL)

        val files = ChapterFiles(root, json)

        assertEquals((101L..200L).toList(), files.readList(NOVEL).map { it.id })
        assertEquals((101L..200L).toSet(), files.chapterIds(NOVEL))
        assertEquals((101L..200L).toList(), novels.chapters(NOVEL).map { it.id })
    }

    @Test
    fun aListTheOldBuildLostEntriesOfIsCompletedFromTheFilesAndItsPartialFileGoes() = runTest {
        val root = folder.newFolder("downloads")
        val files = ChapterFiles(root, json)

        (1L..10L).forEach { files.writeChapter(chapter(it)) }
        files.writeList(NOVEL, (1L..8L).map { chapterResponse(it, NOVEL, it.toInt()) })
        File(files.novelFolder(NOVEL), "chapters.meta.part").writeText("[")

        assertEquals((1L..10L).toList(), DownloadedNovels(files).chapters(NOVEL).map { it.id })
        assertEquals((1L..10L).toList(), files.readList(NOVEL).map { it.id })
        assertFalse(File(files.novelFolder(NOVEL), "chapters.meta.part").exists())
    }
}
