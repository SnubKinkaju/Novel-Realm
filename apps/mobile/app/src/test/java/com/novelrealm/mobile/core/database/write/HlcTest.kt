package com.novelrealm.mobile.core.database.write

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SERVER_TIME = 1_700_000_000_000L

class HlcTest {

    private var wall = SERVER_TIME
    private val monotonic = TestTimeSource()

    private fun hlc(state: HlcSnapshot = HlcSnapshot()) = Hlc(state, { wall }, monotonic)

    @Test
    fun eachStampIsAboveTheLastEvenWhenTheWallClockGoesBack() {
        val clock = hlc(HlcSnapshot(last = SERVER_TIME + 5_000))
        val first = clock.next()

        wall -= 1.hours.inWholeMilliseconds

        assertEquals(SERVER_TIME + 5_001, first)
        assertEquals(first + 1, clock.next())
    }

    @Test
    fun theOffsetToTheServerCorrectsTheWallClock() {
        val clock = hlc()

        clock.onServerTime(serverMillis = SERVER_TIME + 30_000, localMillis = wall)

        assertEquals(SERVER_TIME + 30_000, clock.next())
        assertEquals(30_000L, clock.state().serverOffsetMillis)
    }

    @Test
    fun aFastClockStampsNoFurtherThanTwoMinutesPastTheServerPlusTheTimeElapsedSince() {
        val clock = hlc(HlcSnapshot(last = SERVER_TIME + 3.hours.inWholeMilliseconds, serverOffsetMillis = 1))

        wall = SERVER_TIME + 1.hours.inWholeMilliseconds
        clock.onServerTime(serverMillis = SERVER_TIME, localMillis = wall)

        val bound = SERVER_TIME + 2.minutes.inWholeMilliseconds

        assertTrue(clock.next() <= bound + 1)

        monotonic += 10.seconds
        wall += 2.hours.inWholeMilliseconds

        assertTrue(clock.next() <= bound + 10.seconds.inWholeMilliseconds)
    }

    @Test
    fun aClockSetADayAheadAfterASyncStampsWithinASecondOfTheServer() {
        val clock = hlc(HlcSnapshot(last = SERVER_TIME, serverOffsetMillis = 1))

        clock.onServerTime(serverMillis = SERVER_TIME, localMillis = wall)
        monotonic += 30.seconds
        wall += 1.days.inWholeMilliseconds + 30.seconds.inWholeMilliseconds

        val stamp = clock.next()

        assertTrue("${stamp - SERVER_TIME} ms ahead", stamp <= SERVER_TIME + 31.seconds.inWholeMilliseconds)
    }

    @Test
    fun aClockSetForwardIsTakenAtTheNextSyncWhileJitterIsSmoothed() {
        val clock = hlc()

        clock.onServerTime(serverMillis = SERVER_TIME, localMillis = wall)
        clock.onServerTime(serverMillis = SERVER_TIME + 400, localMillis = wall)

        assertEquals(100L, clock.state().serverOffsetMillis)

        wall += 1.days.inWholeMilliseconds
        clock.onServerTime(serverMillis = SERVER_TIME, localMillis = wall)

        assertEquals(-1.days.inWholeMilliseconds, clock.state().serverOffsetMillis)
        assertTrue(clock.next() <= SERVER_TIME + 2.minutes.inWholeMilliseconds)
    }

    @Test
    fun aStampTheServerClampedBringsTheClockBackToIt() {
        val clock = hlc(HlcSnapshot(last = SERVER_TIME + 1.hours.inWholeMilliseconds))

        clock.clamp(SERVER_TIME)

        assertEquals(SERVER_TIME, clock.last())
        assertEquals(SERVER_TIME + 1, clock.next())
    }

    @Test
    fun anAppliedStampPushesTheNextOnePastIt() {
        val clock = hlc()

        clock.observe(SERVER_TIME + 60_000)

        assertEquals(SERVER_TIME + 60_001, clock.next())
    }
}
