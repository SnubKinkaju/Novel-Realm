package com.novelrealm.mobile.core.sitenetwork.ratelimit

import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PERIOD_MILLIS = 200L
private const val INTERVAL_MILLIS = 100L
private const val TIMEOUT_MILLIS = 5_000L

private val Page = Request.Builder().url("https://novels.example/page").build()

class HostWindowTest {

    private val client = OkHttpClient()

    private fun realClock(): Long = System.nanoTime() / 1_000_000

    @Test(timeout = TIMEOUT_MILLIS)
    fun aBudgetHoldsTheRequestOverItsPermitsUntilThePeriodOfTheFirstPassed() {
        val window = HostWindow(::realClock)

        window.limit(RateLimit(2, PERIOD_MILLIS.milliseconds))

        val first = window.acquire(client.newCall(Page))
        val second = window.acquire(client.newCall(Page))
        val third = window.acquire(client.newCall(Page))

        assertTrue(second - first < PERIOD_MILLIS)
        assertTrue(third - first >= PERIOD_MILLIS)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aRefundedStartLetsTheNextRequestGoAtOnce() {
        var now = 0L
        val window = HostWindow { now }

        window.limit(RateLimit(1, PERIOD_MILLIS.milliseconds))
        window.refund(window.acquire(client.newCall(Page)))
        now = 1

        assertEquals(1L, window.acquire(client.newCall(Page)))
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun theStricterOfTwoBudgetsStays() {
        val window = HostWindow(::realClock)

        window.limit(RateLimit(1, PERIOD_MILLIS.milliseconds))
        window.limit(RateLimit(10, PERIOD_MILLIS.milliseconds))

        val first = window.acquire(client.newCall(Page))
        val second = window.acquire(client.newCall(Page))

        assertTrue(second - first >= PERIOD_MILLIS)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun theIntervalASiteDeclaresHoldsBesideAPeriodOfALowerRate() {
        val window = HostWindow(::realClock)

        window.limit(RateLimit(10, 6.seconds))
        window.limit(RateLimit(1, INTERVAL_MILLIS.milliseconds))

        val first = window.acquire(client.newCall(Page))
        val second = window.acquire(client.newCall(Page))

        assertTrue(second - first >= INTERVAL_MILLIS)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun thePeriodASiteDeclaresHoldsBesideAnIntervalDeclaredFirst() {
        val window = HostWindow(::realClock)

        window.limit(RateLimit(1, (PERIOD_MILLIS / 4).milliseconds))
        window.limit(RateLimit(2, PERIOD_MILLIS.milliseconds))

        val first = window.acquire(client.newCall(Page))
        val second = window.acquire(client.newCall(Page))
        val third = window.acquire(client.newCall(Page))

        assertTrue(second - first >= PERIOD_MILLIS / 4)
        assertTrue(third - first >= PERIOD_MILLIS)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aBudgetThatSparesThePathsOfTheImagesHoldsThePagesAlone() {
        val window = HostWindow(::realClock)
        val image = Request.Builder().url("https://novels.example/wp-content/uploads/cover.jpg").build()

        window.limit(RateLimit(1, TIMEOUT_MILLIS.milliseconds, sparedPaths = listOf("/wp-content/uploads/")))

        val page = window.acquire(client.newCall(Page))
        val cover = window.acquire(client.newCall(image))
        val nextCover = window.acquire(client.newCall(image))

        assertTrue(cover - page < PERIOD_MILLIS)
        assertTrue(nextCover - page < PERIOD_MILLIS)
    }

    @Test
    fun theBackOffDoublesAtEach429UpToAMinuteAndStartsOverOnceTheHostAnswers() {
        val window = HostWindow { 0L }
        val pauses = List(8) { window.backOff(null) }

        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L, 60_000L), pauses)

        window.recovered()

        assertEquals(1_000L, window.backOff(null))
    }

    @Test
    fun theHostsRetryAfterSetsThePause() {
        var now = 0L
        val window = HostWindow { now }

        assertEquals(5_000L, window.backOff(5_000L))
        assertEquals(5_000L, window.pauseLeft())

        now = 6_000

        assertEquals(0L, window.pauseLeft())
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aCanceledCallFailsRatherThanWaitingItsTurn() {
        val window = HostWindow { 0L }

        window.backOff(null)

        val canceled = client.newCall(Page).also { it.cancel() }

        assertTrue(runCatching { window.acquire(canceled) }.exceptionOrNull() is IOException)
    }
}
