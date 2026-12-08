package com.novelrealm.mobile.core.data.live

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val GROWTH_FACTOR = 2

/**
 * When to connect again to a live stream: [initial] after a failure, then twice as long after each new failure up to
 * [maximum], and back to [initial] once a connection has held for [stable], so that a server restarting is not
 * hammered and a phone coming back from a tunnel reconnects at once.
 *
 * A connection that ends sooner than [stable] counts as a failure: a server that closes every stream right after
 * accepting it, as one evicting the oldest streams of an account does, would otherwise be reconnected to every second.
 */
class ReconnectionPolicy(
    private val initial: Duration = 1.seconds,
    private val maximum: Duration = 30.seconds,
    private val stable: Duration = 10.seconds,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {

    private var next = initial
    private var openedAt: TimeMark? = null
    private var openedBefore = false

    /** Records an open connection; answers whether one opened before, the changes made in between being unknown. */
    fun opened(): Boolean {
        val reopened = openedBefore

        openedAt = timeSource.markNow()
        openedBefore = true

        return reopened
    }

    /** The wait before the next attempt, which makes the one after it longer. */
    fun nextDelay(): Duration {
        val held = openedAt?.let { it.elapsedNow() >= stable } ?: false

        if (held) next = initial
        openedAt = null

        val delay = next

        next = (next * GROWTH_FACTOR).coerceAtMost(maximum)

        return delay
    }
}
