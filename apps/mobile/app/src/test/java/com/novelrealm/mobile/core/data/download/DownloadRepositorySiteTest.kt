package com.novelrealm.mobile.core.data.download

import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.core.data.sitetext.CHIKARI_EDITION
import com.novelrealm.mobile.core.data.sitetext.CHIKARI_READ
import com.novelrealm.mobile.core.data.sitetext.CHIKARI_SLUG
import com.novelrealm.mobile.core.data.sitetext.chapterCache
import com.novelrealm.mobile.core.data.sitetext.chikariEdition
import com.novelrealm.mobile.core.data.sitetext.chikariFirstChapter
import com.novelrealm.mobile.core.data.sitetext.chikariSource
import com.novelrealm.mobile.core.data.sitetext.recordedChikari
import com.novelrealm.mobile.core.data.sitetext.siteFirstTexts
import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.sitenetwork.ratelimit.HostRateLimits
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimitInterceptor
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val NOVEL = 3L
private const val FIRST = 12L
private const val LOCKED = 13L
private const val NOT_FOUND = 404
private const val TOO_MANY_REQUESTS = 429
private const val LONG_PAUSE_SECONDS = 3_600L
private const val MILLIS_PER_SECOND = 1_000L

/** The downloads of chapters read on their site go through the budget of its host, and give up as Mihon gives up. */
class DownloadRepositorySiteTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }
    private val root get() = folder.root.resolve("downloads")
    private val novel = novelDetailResponse(NOVEL).copy(editions = listOf(chikariEdition(NOVEL)))

    /** The server has no text for these chapters, so that what the site does decides. */
    private val server = ChapterTextSource { _, _ -> ApiResult.Error(NOT_FOUND, "No chapter") }

    // SystemClock, the clock of the app, has no body outside Android.
    private val limits = HostRateLimits { System.nanoTime() / 1_000_000 }

    private fun TestScope.downloads(site: SiteStub): DownloadRepository {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val files = ChapterFiles(root, json)
        val behindBudget = OkHttpClient.Builder().addInterceptor(RateLimitInterceptor(limits)).addInterceptor(site)
            .build()
        // The site stands where the network does, behind the budget of its host: a source moves that budget after
        // every other interceptor of its client, so a stub among them would come before it.
        val network = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> behindBudget.newCall(chain.request()).execute() }).build()
        val texts = siteFirstTexts(chikariSource(network, folder.root), server, chapterCache(folder.root))

        return DownloadRepository(DownloadedShelf(files, DownloadIndex(files::scan), dispatcher), ChapterFetcher(texts),
            DownloadQueueStore(folder.root.resolve("queue.journal"), null),
            DownloadSettingsStore(InMemorySharedPreferences()), backgroundScope)
    }

    private fun chapter(id: Long, number: Int) = chapterResponse(id, NOVEL, number)
        .copy(editionId = CHIKARI_EDITION, address = "/novels/$CHIKARI_SLUG/$number")

    @Test
    fun aChapterTheSiteAsksToWaitForIsSentAgainByTheBudgetOfItsHostThenKept() = runTest {
        val answers = AtomicInteger()
        val site = SiteStub { request ->
            if (answers.getAndIncrement() == 0) SiteAnswer("", TOO_MANY_REQUESTS, mapOf("Retry-After" to "0"))
            else recordedChikari(request)
        }

        val downloads = downloads(site)

        downloads.enqueue(DownloadRequest(novel, listOf(chapter(FIRST, 1)))).join()

        assertEquals(DownloadRun.DONE, downloads.run { null })
        assertEquals(listOf(CHIKARI_READ, CHIKARI_READ), site.paths)
        assertEquals(setOf(FIRST), downloads.downloaded.value[NOVEL])
        assertEquals(chikariFirstChapter(), ChapterFiles(root, json).readChapter(NOVEL, FIRST)?.content)
    }

    @Test
    fun aSiteThatAsksForALongPauseHoldsItsChapterInTheQueueRatherThanTheRunWaitingForIt() = runTest {
        val site = SiteStub { SiteAnswer("", TOO_MANY_REQUESTS, mapOf("Retry-After" to "$LONG_PAUSE_SECONDS")) }
        val downloads = downloads(site)
        val asked = System.currentTimeMillis()

        downloads.enqueue(DownloadRequest(novel, listOf(chapter(FIRST, 1)))).join()

        val run = downloads.run { null }
        val held = downloads.queue.value.items.single()

        assertEquals(DownloadRun.HELD, run)
        assertTrue(held.waitsUntil > asked + LONG_PAUSE_SECONDS * MILLIS_PER_SECOND / 2)
        assertTrue(currentTime < LONG_PAUSE_SECONDS * MILLIS_PER_SECOND)
        assertEquals(DownloadPhase.QUEUED, held.state)
        assertEquals(1, held.attempts)
        assertEquals(listOf(CHIKARI_READ), site.paths)
    }

    @Test
    fun aLockedChapterIsInErrorAtOnceWhileTheOthersOfItsSiteDownload() = runTest {
        val site = SiteStub(::recordedChikari)
        val downloads = downloads(site)

        downloads.enqueue(DownloadRequest(novel, listOf(chapter(LOCKED, 3), chapter(FIRST, 1)))).join()
        downloads.run { null }

        assertEquals(listOf(DownloadPhase.ERROR), downloads.queue.value.items.map { it.state })
        assertEquals(1, site.paths.count { it.endsWith("/chapters/3/read") })
        assertEquals(setOf(FIRST), downloads.downloaded.value[NOVEL])
    }
}
