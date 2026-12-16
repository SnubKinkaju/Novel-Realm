package com.novelrealm.mobile.core.database.write

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** How far past the server's time a stamp may go: the server clamps anything beyond it. */
val HLC_SERVER_SKEW_MILLIS = 2.minutes.inWholeMilliseconds

private const val OFFSET_SMOOTHING = 0.25

/** How far past the server's time, as the device last learnt it, a stamp of this device goes at most. */
private val CEILING_MARGIN_MILLIS = 1.seconds.inWholeMilliseconds

/** A measured offset this far from the one held is a change of the device's clock, taken at once, not smoothed. */
private val OFFSET_STEP_MILLIS = 5.seconds.inWholeMilliseconds

/** What a profile keeps of its clock between two launches: the last stamp given, and the offset to the server. */
data class HlcSnapshot(val last: Long = 0, val serverOffsetMillis: Long = 0)

/**
 * The hybrid logical clock of a profile, which stamps every value the member writes: the device's time corrected by
 * the server's, never below the stamp before. A fast device clock cannot push stamps ahead of the server: once a sync
 * told the server's time, no stamp passes it by more than a second, plus the time elapsed since on the monotonic
 * clock, so that an edit another device makes a moment later wins. A clock set forward or back between two syncs
 * moves the offset at once; only the jitter of the measures is smoothed.
 */
class Hlc(
    initial: HlcSnapshot,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val monotonic: TimeSource = TimeSource.Monotonic,
) {

    private val lock = Any()
    private var last = initial.last
    private var offset = initial.serverOffsetMillis
    private var hasOffset = initial.serverOffsetMillis != 0L
    private var ceiling: Ceiling? = null

    /** The last stamp given, which the profile persists once per transaction. */
    fun last(): Long = synchronized(lock) { last }

    fun state(): HlcSnapshot = synchronized(lock) { HlcSnapshot(last, offset) }

    /** A stamp above every stamp given before, as close to the server's time as the device knows it. */
    fun next(): Long = synchronized(lock) {
        val candidate = wallClock() + offset
        val bounded = ceiling?.let { min(candidate, it.millis()) } ?: candidate

        last = max(bounded, last + 1)
        last
    }

    /** A stamp the profile took from the server: the next one comes after it. */
    fun observe(stamp: Long) = synchronized(lock) {
        last = max(last, stamp)
    }

    /** The server lowered a stamp this device pushed: the clock goes back to it, so the next ones follow the server. */
    fun clamp(stamp: Long) = synchronized(lock) {
        last = min(last, stamp)
    }

    /** The server's time at a response the device received at [localMillis]. */
    fun onServerTime(serverMillis: Long, localMillis: Long) = synchronized(lock) {
        val measured = serverMillis - localMillis

        val stepped = !hasOffset || abs(measured - offset) > OFFSET_STEP_MILLIS

        offset = if (stepped) measured else (offset + (measured - offset) * OFFSET_SMOOTHING).roundToLong()
        hasOffset = true
        ceiling = Ceiling(serverMillis + CEILING_MARGIN_MILLIS, monotonic.markNow())
        last = min(last, serverMillis + HLC_SERVER_SKEW_MILLIS)
    }

    private class Ceiling(private val atMark: Long, private val mark: TimeMark) {
        fun millis(): Long = atMark + mark.elapsedNow().inWholeMilliseconds
    }
}
