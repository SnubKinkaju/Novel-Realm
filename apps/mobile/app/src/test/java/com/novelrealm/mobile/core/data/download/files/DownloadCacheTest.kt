package com.novelrealm.mobile.core.data.download.files

import com.novelrealm.mobile.core.data.download.DownloadTestbed
import com.novelrealm.mobile.core.data.download.TEST_SITE_KEY
import com.novelrealm.mobile.core.data.download.TEST_SOURCE_ID
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.networkNovel
import java.io.File
import java.nio.file.Files
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadCacheTest {

    @Test
    fun aReinstallFindsTheFilesItsFolderKeptWithoutAnIndex() = runTest {
        val bed = DownloadTestbed.open(backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val (novel, chapters) = bed.novelWithChapters(3)

        bed.writeOnDisk(novel, chapters[0])
        bed.writeOnDisk(novel, chapters[2])

        assertEquals(setOf(chapters[0].id, chapters[2].id), bed.cache.getDownloadedChapterIds(chapters, novel))
        assertEquals(mapOf(novel.id to 2), bed.cache.getDownloadCounts(listOf(novel)))
        assertEquals(1, bed.scans)
    }

    @Test
    fun aWriteInProgressIsNotADownload() = runTest {
        val bed = DownloadTestbed.open(backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val (novel, chapters) = bed.novelWithChapters(1)
        val file = bed.fileOf(novel, chapters[0])

        file.parentFile.mkdirs()
        File(file.path + DownloadProvider.TMP_SUFFIX).writeText("Half a chap")

        assertFalse(bed.cache.isChapterDownloaded(chapters[0].url, novel))
    }

    @Test
    fun theDownloadsAreSharedByEveryProfileThroughTheAddressesOfTheirNovelAndChapters() = runTest {
        val bed = DownloadTestbed.open(backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val (novel, chapters) = bed.novelWithChapters(2)

        bed.writeOnDisk(novel, chapters[1])

        // Another profile stores the same novel and chapters under ids of its own
        val other = networkNovel(sourceId = TEST_SOURCE_ID, url = novel.url).copy(id = novel.id + 100)
        val otherChapters = (1..2).map { networkChapter(other.id, it).copy(id = chapters.last().id + it) }

        assertEquals(setOf(otherChapters[1].id), bed.cache.getDownloadedChapterIds(otherChapters, other))
    }

    @Test
    fun rowsAskTheCacheAndNeverTheDisk() = runTest {
        val bed = DownloadTestbed.open(backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val (novel, chapters) = bed.novelWithChapters(1432)
        val downloaded = chapters.take(20).onEach { bed.writeOnDisk(novel, it) }

        // Every row of a chapter list of 1,432 chapters asks, and the list asks for the set once more
        val answers = chapters.map { bed.cache.isChapterDownloaded(it.url, novel) }
        val ids = bed.cache.getDownloadedChapterIds(chapters, novel)

        assertEquals(20, answers.count { it })
        assertEquals(downloaded.map { it.id }.toSet(), ids)
        assertEquals(1, bed.scans)

        // Files deleted behind the app's back change nothing until the cache scans again: no row read the disk
        File(bed.root, TEST_SITE_KEY).deleteRecursively()

        assertTrue(chapters.take(20).all { bed.cache.isChapterDownloaded(it.url, novel) })
        assertEquals(1, bed.scans)

        bed.cache.invalidateCache()

        assertFalse(bed.cache.isChapterDownloaded(chapters[0].url, novel))
        assertEquals(2, bed.scans)
    }

    @Test
    fun theScanIsRenewedAfterAnHour() = runTest {
        val bed = DownloadTestbed.open(backgroundScope, UnconfinedTestDispatcher(testScheduler))
        val (novel, chapters) = bed.novelWithChapters(1)

        bed.cache.getTotalDownloadCount()
        bed.writeOnDisk(novel, chapters[0])
        bed.now += 59 * MINUTE

        assertFalse(bed.cache.isChapterDownloaded(chapters[0].url, novel))

        bed.now += 2 * MINUTE

        assertTrue(bed.cache.isChapterDownloaded(chapters[0].url, novel))
        assertEquals(2, bed.scans)
    }

    @Test
    fun theIndexOnDiskStandsForTheFirstScanOfTheNextStart() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val bed = DownloadTestbed.open(backgroundScope, dispatcher)
        val (novel, chapters) = bed.novelWithChapters(2)

        bed.writeOnDisk(novel, chapters[0])
        bed.cache.getTotalDownloadCount()
        bed.cache.addChapter(bed.writeOnDisk(novel, chapters[1]))
        advanceTimeBy(2.minutes)
        runCurrent()

        var scans = 0
        val next = DownloadCache(backgroundScope, DownloadCacheDisk({
            scans++
            scanDownloads(bed.root)
        }, DownloadDiskIndex(File(bed.root.parentFile, "${bed.root.name}.index")), { bed.now }), dispatcher)

        assertEquals(setOf(chapters[0].id, chapters[1].id), next.getDownloadedChapterIds(chapters, novel))
        assertEquals(0, scans)
    }

    @Test
    fun aScanNamesEachFolderByTheKeyItsSourceIdDerivesFrom() {
        val root = Files.createTempDirectory("downloads").toFile()

        File(root, "$TEST_SITE_KEY/novel/chapter.txt").apply {
            parentFile.mkdirs()
            writeText("Text")
        }

        val scanned = scanDownloads(root)

        assertEquals(setOf("chapter.txt"), scanned.sourceDirs.getValue(TEST_SITE_KEY).novelDirs.getValue("novel")
            .chapterFiles)
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
