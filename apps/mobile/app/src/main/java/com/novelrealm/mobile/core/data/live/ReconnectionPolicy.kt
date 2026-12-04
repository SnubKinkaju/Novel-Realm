package com.novelrealm.mobile.core.data.live

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val GROWTH_FACTOR = 2

/**
 * When to connect again to a live stream: [initial] after a failure, then twice as long after each new failure up to
 * [maximum], and back to [initial] once a connection opens, so that a server restarting is not hammered and a phone
 * coming back from a tunnel reconnects at once.
 */
class ReconnectionPolicy(
    private val initial: Duration = 1.seconds,
    private val maximum: Duration = 30.seconds,
) {

    private var next = initial
    private var openedBefore = false

    /** Records an open connection; answers whether one opened before, the changes made in between being unknown. */
    fun opened(): Boolean {
        val reopened = openedBefore

        next = initial
        openedBefore = true

        return reopened
    }

    /** The wait before the next attempt, which makes the one after it longer. */
    fun nextDelay(): Duration {
        val delay = next

        next = (next * GROWTH_FACTOR).coerceAtMost(maximum)

        return delay
    }
}
