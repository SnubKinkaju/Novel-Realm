package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.chapterText
import com.novelrealm.mobile.core.data.chaptertext.siteError
import com.novelrealm.mobile.core.network.ApiResult
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL = 3L
private const val EDITION = 9L
private const val CHAPTER = 12L
private const val SERVER_ERROR = 500
private const val NOW = 1_000_000L

class ChapterFetcherTest {

    private val page = "https://chikari.moe/novels/la-vigie/2"

    @Test
    fun aQueuedChapterIsReadWithWhatTheListOfItsNovelSaidOfIt() = runTest {
        val listed = chapterResponse(CHAPTER, NOVEL, 2, "La vigie").copy(editionId = EDITION, address = "/novels/2")
        val asked = mutableListOf<ChapterResponse?>()
        val fetcher = ChapterFetcher(ChapterTextSource { _, chapter ->
            asked += chapter
            ApiResult.Success(chapterText(checkNotNull(chapter), "Texte"))
        })

        fetcher.fetch(listed.toDownload(novelDetailResponse(NOVEL)))

        assertEquals(listOf<ChapterResponse?>(listed), asked)
    }

    @Test
    fun aChapterOfAQueueFromBeforeTheEditionsIsOfTheFirstEditionOfItsNovel() {
        val old = ChapterDownload(NOVEL, "Roman", CHAPTER, 2, "La vigie")

        assertEquals(NOVEL, old.summary().editionId)
        assertNull(old.summary().address)
    }

    @Test
    fun aFailureNoAttemptCanHelpIsNotTriedAgain() {
        assertNull(siteError(SiteFailure.LOCKED, page).retryDelay(0))
        assertNull(siteError(SiteFailure.NOT_FOUND, page).retryDelay(0))
        assertNull(siteError(SiteFailure.CHALLENGE, page).retryDelay(0))
        assertNull(siteError(SiteFailure.IMAGES_ONLY, page).retryDelay(0))
    }

    @Test
    fun theAttemptsWaitTwoFourThenEightSecondsAsMihonWaits() {
        val down = siteError(SiteFailure.DOWN, page)

        assertEquals(listOf(2.seconds, 4.seconds, 8.seconds), (0..2).map { down.retryDelay(it) })
        assertEquals(2.seconds, ApiResult.Error(SERVER_ERROR, "").retryDelay(0))
    }

    @Test
    fun aSiteThatAskedForAPauseIsLeftAloneAtLeastThatLong() {
        val limited = siteError(SiteFailure.RATE_LIMITED, page, retryAfter = 60.seconds)

        assertEquals(60.seconds, limited.retryDelay(0))
        assertEquals(8.seconds, siteError(SiteFailure.RATE_LIMITED, page, retryAfter = 1.seconds).retryDelay(2))
    }

    @Test
    fun aShortWaitIsWaitedInTheRunAsMihonsDownloaderWaits() {
        val down = siteError(SiteFailure.DOWN, page)
        val failed = running(0).afterFailure(failing(0), down, NOW).items.single()

        assertEquals(2.seconds, down.waitInRun(failing(0)))
        assertEquals(0L, failed.waitsUntil)
        assertEquals(1, failed.attempts)
    }

    @Test
    fun aLongPauseTheSiteAskedForHoldsTheChapterInTheQueueRatherThanTheRun() {
        val limited = siteError(SiteFailure.RATE_LIMITED, page, retryAfter = 1.hours)
        val held = running(0).afterFailure(failing(0), limited, NOW).items.single()

        assertNull(limited.waitInRun(failing(0)))
        assertEquals(DownloadPhase.QUEUED, held.state)
        assertEquals(1, held.attempts)
        assertEquals(NOW + 1.hours.inWholeMilliseconds, held.waitsUntil)
    }

    @Test
    fun theLastAttemptAndALostNetworkHoldNothing() {
        val limited = siteError(SiteFailure.RATE_LIMITED, page, retryAfter = 1.hours)
        val offline = ApiResult.Error(null, "Connection reset")
        val last = running(MAX_ATTEMPTS - 1).afterFailure(failing(MAX_ATTEMPTS - 1), limited, NOW).items.single()
        val lost = running(1).afterFailure(failing(1), offline, NOW).items.single()

        assertNull(limited.waitInRun(failing(MAX_ATTEMPTS - 1)))
        assertEquals(DownloadPhase.ERROR, last.state)
        assertEquals(0L, last.waitsUntil)
        assertNull(offline.waitInRun(failing(0)))
        assertEquals(DownloadPhase.QUEUED, lost.state)
        assertEquals(0L, lost.waitsUntil)
    }

    private fun failing(attempts: Int) = ChapterDownload(NOVEL, "Roman", CHAPTER, 2, "La vigie", attempts = attempts)

    private fun running(attempts: Int) =
        DownloadQueue(listOf(failing(attempts).copy(state = DownloadPhase.DOWNLOADING)))
}
