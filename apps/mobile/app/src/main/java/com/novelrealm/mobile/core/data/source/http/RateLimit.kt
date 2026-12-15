// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, core/src/main/kotlin/keiyoushi/network/RateLimit.kt.
// Modified for Novel Realm: the monotonic clock of the JVM in place of Android's SystemClock, the window apart from
// the interceptor so that a test drives its clock, the rules in a list safe to read while one is added, and the rule
// of an address readable with the pace of its window, so that a test checks the rules a source declares.
package com.novelrealm.mobile.core.data.source.http

import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Lets at most [permits] requests leave for the site every [period], at least [interval] apart, as a source declares
 * in its client. Each call adds a rule to the one rate limiter of the client; the first rule whose [shouldLimit]
 * accepts the address applies, so the narrower rules come first:
 * ```
 * builder.rateLimit(5) { it.host == "api.example.org" }.rateLimit(20)
 * ```
 * A request waits on the thread OkHttp sends it from; a redirect or a retry of the same call does not count again.
 */
fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    period: Duration = 1.seconds,
    interval: Duration = Duration.ZERO,
    shouldLimit: (HttpUrl) -> Boolean = { true },
): OkHttpClient.Builder = apply {
    val window = RateWindow(permits, period, interval)
    val rule = RateLimitRule(window, shouldLimit)
    val existing = networkInterceptors().filterIsInstance<RateLimitInterceptor>().firstOrNull()

    if (existing != null) {
        existing.addRule(rule)
    } else {
        if (RateLimitInterceptor.Tagging !in interceptors()) addInterceptor(RateLimitInterceptor.Tagging)
        addNetworkInterceptor(RateLimitInterceptor(rule))
    }
}

internal class RateLimitRule(val window: RateWindow, val shouldLimit: (HttpUrl) -> Boolean)

internal class RateLimitInterceptor(rule: RateLimitRule) : Interceptor {

    /** Marks a call once its request has waited its turn, so that its redirects and retries leave at once. */
    private class Counted {
        val done = AtomicBoolean(false)
    }

    object Tagging : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response =
            chain.proceed(chain.request().newBuilder().tag(Counted::class.java, Counted()).build())
    }

    private val rules = CopyOnWriteArrayList(listOf(rule))

    fun addRule(rule: RateLimitRule) {
        rules += rule
    }

    /** The rule a request to [url] waits on: the first that accepts it, or none. */
    fun ruleFor(url: HttpUrl): RateLimitRule? = rules.firstOrNull { it.shouldLimit(url) }

    override fun intercept(chain: Interceptor.Chain): Response {
        val call = chain.call()
        val request = chain.request()

        if (call.isCanceled()) throw IOException("Canceled")

        val rule = ruleFor(request.url) ?: return chain.proceed(request)
        val counted = request.tag(Counted::class.java)

        if (counted == null || counted.done.compareAndSet(false, true)) rule.window.acquire(call)

        return chain.proceed(request)
    }
}

/** The requests sent in the last period, as a sliding window, and the time of the last one. */
internal class RateWindow(
    val permits: Int,
    val period: Duration,
    val interval: Duration,
    private val clock: () -> Long = System::nanoTime,
) {
    private val periodNanos = period.inWholeNanoseconds
    private val intervalNanos = interval.inWholeNanoseconds
    private val sent = ArrayDeque<Long>(permits)
    private val lock = ReentrantLock(true)
    private val turn = lock.newCondition()
    private var lastSent: Long? = null

    /** Waits until a request may leave, then counts it; fails when [call] is canceled meanwhile. */
    fun acquire(call: Call) = lock.withLock {
        var wait = waitBefore(clock())

        while (wait > 0) {
            if (call.isCanceled()) throw IOException("Canceled")

            turn.awaitNanos(wait)
            wait = waitBefore(clock())
        }

        val now = clock()
        sent.addLast(now)
        lastSent = now
    }

    /** How long, in nanoseconds, a request has to wait at [now] before it may leave. */
    fun waitBefore(now: Long): Long = lock.withLock {
        while (sent.isNotEmpty() && now - sent.first() >= periodNanos) sent.removeFirst()

        val windowWait = if (sent.size < permits) 0L else periodNanos - (now - sent.first())
        val intervalWait = lastSent?.let { intervalNanos - (now - it) } ?: 0L

        maxOf(windowWait, intervalWait, 0L)
    }
}
