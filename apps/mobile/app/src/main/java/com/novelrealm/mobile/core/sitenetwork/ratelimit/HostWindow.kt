/*
 * Copyright 2015 Javier Tomás
 * Copyright 2024 Mihon Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported from Mihon (https://github.com/mihonapp/mihon) at commit 6770b88:
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/RateLimitInterceptor.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.ratelimit

import java.io.IOException
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.max
import kotlin.math.min
import okhttp3.Call
import okhttp3.HttpUrl

private const val FIRST_BACK_OFF_MILLIS = 1_000L
private const val LONGEST_BACK_OFF_MILLIS = 60_000L

/**
 * The budgets of one host, the queue of Mihon's `RateLimitInterceptor` taken out of it so that every client shares it:
 * a request starts once each budget that counts it has a permit left in its period, in the order the requests asked,
 * and none starts while the host asked the app to pause. A host no source gave a budget to is only held by its pauses.
 */
internal class HostWindow(private val clock: () -> Long) {

    private val budgets = mutableListOf<Budget>()
    private val fairLock = Semaphore(1, true)
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private var pausedUntil = 0L
    private var backOffMillis = 0L

    /**
     * Every budget declared for the host holds, as keiyoushi holds the permits of a period and the interval between two
     * requests at once: those of two sources of one site, and the period and the interval of one rule.
     */
    fun limit(next: RateLimit) = lock.withLock {
        if (budgets.none { it.limit == next }) budgets += Budget(next)

        changed.signalAll()
    }

    /** Blocks until the request of [call] to [url] may start, and returns the instant it started at. */
    fun acquire(call: Call, url: HttpUrl = call.request().url): Long {
        try {
            fairLock.acquire()
        } catch (interrupted: InterruptedException) {
            throw IOException(interrupted)
        }

        try {
            return lock.withLock { awaitTurn(call, url) }
        } finally {
            fairLock.release()
        }
    }

    /** A cached answer reached no server, so it gives its start back, as in Mihon. */
    fun refund(start: Long) = lock.withLock {
        val refunded = budgets.count { it.starts.remove(start) }

        if (refunded > 0) changed.signalAll()
    }

    /**
     * The host answered 429: no request starts before [retryAfterMillis] passed, or before a pause that doubles at each
     * 429 in a row when the host named none. Returns the pause.
     */
    fun backOff(retryAfterMillis: Long?): Long = lock.withLock {
        backOffMillis = if (backOffMillis == 0L) FIRST_BACK_OFF_MILLIS else backOffMillis * 2
        backOffMillis = min(backOffMillis, LONGEST_BACK_OFF_MILLIS)

        val pause = retryAfterMillis ?: backOffMillis

        pausedUntil = max(pausedUntil, clock() + pause)

        pause
    }

    /** The host answered something other than 429: the next 429 starts the pauses over. */
    fun recovered() = lock.withLock { backOffMillis = 0L }

    fun pauseLeft(): Long = lock.withLock { max(0L, pausedUntil - clock()) }

    private fun awaitTurn(call: Call, url: HttpUrl): Long {
        while (true) {
            if (call.isCanceled()) throw IOException("Canceled")

            val now = clock()
            val counting = budgets.filter { it.limit.counts(url) }
            val wait = max(pausedUntil - now, counting.maxOfOrNull { it.waitBefore(now) } ?: 0L)

            if (wait <= 0L) {
                counting.forEach { it.starts.addLast(now) }

                return now
            }

            // A refund or a new budget wakes the queue early; an interruption only checks the call again, as Mihon.
            runCatching { changed.await(wait, TimeUnit.MILLISECONDS) }
        }
    }

    /** One budget of the host and the starts it counted within its period. */
    private class Budget(val limit: RateLimit) {
        val starts = ArrayDeque<Long>()

        // Once the budget is spent, the request waits for as many starts as it went over to leave the period.
        fun waitBefore(now: Long): Long {
            val periodStart = now - limit.period.inWholeMilliseconds

            while (starts.isNotEmpty() && starts.first() <= periodStart) starts.removeFirst()

            return if (starts.size < limit.permits) 0L else starts[starts.size - limit.permits] - periodStart
        }
    }
}
