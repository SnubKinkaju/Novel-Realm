package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.catalog.chapterDetailResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val NOVEL = 3L
private const val OK = 200
private const val OTHER_NOVEL = 4L
private const val OTHER_OFFSET = 1_000L
private const val MID_BATCH_MILLIS = 4_000L

class DownloadRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }

    /** The list of the chapters of a novel, counting its writes. */
    private class CountingFiles(root: File, json: Json) : ChapterFiles(root, json) {
        var listWrites = 0

        override fun writeList(novelId: Long, chapters: List<ChapterResponse>) {
            listWrites++
            super.writeList(novelId, chapters)
        }
    }

    /** Answers `GET /api/chapters/{id}` with the chapter of that id, as the API would. */
    private val server = Interceptor { chain ->
        val id = chain.request().url.pathSegments.last().toLong()
        val chapter = chapterDetailResponse(chapterResponse(id, novelOf(id), id.toInt()), "Texte $id")

        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(OK)
            .message("stub")
            .body(json.encodeToString(ChapterDetailResponse.serializer(), chapter).toResponseBody(
                "application/json".toMediaType()))
            .build()
    }

    private fun TestScope.repository(files: ChapterFiles, scope: CoroutineScope): DownloadRepository {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = OkHttpClient.Builder().addInterceptor(server).build()
        val fetcher = ChapterFetcher(client, "http://localhost/".toHttpUrl(), json, dispatcher)
        val store = DownloadQueueStore(folder.root.resolve("queue.journal"), null)

        return DownloadRepository(DownloadedShelf(files, DownloadIndex(files::scan), dispatcher), fetcher, store,
            DownloadSettingsStore(InMemorySharedPreferences()), scope)
    }

    private fun chapters(count: Long, novelId: Long = NOVEL) =
        (1L..count).map { it + (novelId - NOVEL) * OTHER_OFFSET }.map { chapterResponse(it, novelId, it.toInt()) }

    /** The chapters of the second novel have ids past [OTHER_OFFSET]. */
    private fun novelOf(chapterId: Long) = NOVEL + chapterId / OTHER_OFFSET

    private fun assertListsMatchTheFiles(root: File, downloads: DownloadRepository, novelId: Long) {
        val files = ChapterFiles(root, json)

        assertEquals(files.chapterIds(novelId), files.readList(novelId).map { it.id }.toSet())
        assertEquals(files.chapterIds(novelId), downloads.downloaded.value[novelId].orEmpty())
    }

    @Test
    fun aBatchOfTwoHundredChaptersWritesTheListOfItsNovelOnce() = runTest {
        val root = folder.newFolder("downloads")
        val files = CountingFiles(root, json)
        val downloads = repository(files, backgroundScope)

        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(200L))).join()

        assertEquals(DownloadRun.DONE, downloads.run { null })
        assertEquals(1, files.listWrites)
        assertEquals((1L..200L).toList(), ChapterFiles(root, json).readList(NOVEL).map { it.id })
    }

    @Test
    fun aChapterWrittenCountsAsDownloadedWhenTheDiskRefusesTheListOfItsNovel() = runTest {
        val root = folder.newFolder("downloads")
        val downloads = repository(ChapterFiles(root, json), backgroundScope)

        File(root, "$NOVEL/chapters.meta/taken").mkdirs()
        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(3L))).join()

        assertEquals(DownloadRun.DONE, downloads.run { null })
        assertTrue(downloads.queue.value.items.isEmpty())
        assertEquals(setOf(1L, 2L, 3L), downloads.downloaded.value[NOVEL])
    }

    @Test
    fun aNovelFileTheDiskRefusesFailsItsChaptersAndIsWrittenOnceTheDiskTakesIt() = runTest {
        val root = folder.newFolder("downloads")
        val downloads = repository(ChapterFiles(root, json), backgroundScope)
        val blocker = File(root, "$NOVEL").apply { writeText("") }

        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(2L))).join()
        downloads.run { null }

        assertEquals(listOf(DownloadPhase.ERROR, DownloadPhase.ERROR), downloads.queue.value.items.map { it.state })

        blocker.delete()
        downloads.resume()

        assertEquals(DownloadRun.DONE, downloads.run { null })
        assertEquals(NOVEL, ChapterFiles(root, json).readNovel(NOVEL)?.id)
        assertEquals(setOf(1L, 2L), downloads.downloaded.value[NOVEL])
    }

    @Test
    fun theQueueOnTheDiskFollowsTheRun() = runTest {
        val downloads = repository(ChapterFiles(folder.newFolder("downloads"), json), backgroundScope)

        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(10L))).join()
        testScheduler.advanceUntilIdle()

        assertEquals(10, DownloadQueueStore(folder.root.resolve("queue.journal"), null).read().items.size)

        downloads.run { null }
        testScheduler.advanceUntilIdle()

        assertEquals(DownloadQueue(), DownloadQueueStore(folder.root.resolve("queue.journal"), null).read())
    }

    @Test
    fun aNovelCancelledInTheMiddleOfABatchOfTwoKeepsTheListOfWhatItDownloaded() = runTest {
        val root = folder.newFolder("downloads")
        val downloads = repository(ChapterFiles(root, json), backgroundScope)

        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(100L))).join()
        downloads.enqueue(DownloadRequest(novelDetailResponse(OTHER_NOVEL), chapters(100L, OTHER_NOVEL))).join()

        val run = async { downloads.run { null } }

        advanceTimeBy(MID_BATCH_MILLIS)
        downloads.cancelSeries(NOVEL)

        assertEquals(DownloadRun.DONE, run.await())
        assertEquals(100, downloads.downloaded.value[OTHER_NOVEL]?.size)
        assertTrue(downloads.downloaded.value[NOVEL].orEmpty().size in 1..99)
        assertListsMatchTheFiles(root, downloads, NOVEL)
        assertListsMatchTheFiles(root, downloads, OTHER_NOVEL)
    }

    @Test
    fun chaptersDeletedWhileTheirNovelDownloadsLeaveItsListEqualToItsFiles() = runTest {
        val root = folder.newFolder("downloads")
        val downloads = repository(ChapterFiles(root, json), backgroundScope)

        downloads.enqueue(DownloadRequest(novelDetailResponse(NOVEL), chapters(100L))).join()

        val run = async { downloads.run { null } }

        advanceTimeBy(MID_BATCH_MILLIS)

        val deleted = downloads.downloaded.value[NOVEL].orEmpty().take(5)

        downloads.delete(NOVEL, deleted).join()

        assertEquals(DownloadRun.DONE, run.await())
        assertEquals(95, downloads.downloaded.value[NOVEL]?.size)
        assertTrue(deleted.none { it in downloads.downloaded.value[NOVEL].orEmpty() })
        assertListsMatchTheFiles(root, downloads, NOVEL)
    }
}
