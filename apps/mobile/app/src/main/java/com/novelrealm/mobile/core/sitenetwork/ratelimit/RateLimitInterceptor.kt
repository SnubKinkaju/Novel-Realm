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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/SpecificHostRateLimitInterceptor.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.ratelimit

import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import kotlin.time.Duration.Companion.milliseconds
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

private const val TOO_MANY_REQUESTS = 429
private const val RETRIES = 2

/** A pause a request waits through; a longer one fails it at once, for the screen to say when to try again. */
private const val LONGEST_WAIT_MILLIS = 20_000L

/**
 * Holds each request to the budgets of its host in [limits], as Mihon's `RateLimitInterceptor` holds it to the budget
 * of its client, and honours the host when it answers 429: the host pauses for its `Retry-After`, or for a pause that
 * doubles at each 429 in a row, and the request leaves again, twice at most. A request that would wait longer than 20
 * seconds, or a third 429, fails with a `SiteRateLimitedException`.
 */
class RateLimitInterceptor internal constructor(
    private val limits: HostRateLimits,
    private val wallClock: () -> Long,
) : Interceptor {

    constructor(limits: HostRateLimits) : this(limits, System::currentTimeMillis)

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val window = limits.window(request.url.host)
        var retries = 0

        while (true) {
            failIfPausedTooLong(request, window.pauseLeft())

            val start = window.acquire(chain.call(), request.url)
            val response = chain.proceed(request)

            if (response.networkResponse == null) window.refund(start)

            if (response.code != TOO_MANY_REQUESTS) {
                window.recovered()

                return response
            }

            response.close()

            val pause = window.backOff(retryAfterMillis(response.header("Retry-After"), wallClock()))

            if (retries == RETRIES || !request.canBeSentAgain()) throw rateLimited(request, pause)

            retries++
        }
    }

    private fun failIfPausedTooLong(request: Request, pauseLeft: Long) {
        if (pauseLeft > LONGEST_WAIT_MILLIS) throw rateLimited(request, pauseLeft)
    }

    private fun rateLimited(request: Request, pauseMillis: Long) =
        SiteRateLimitedException(request.url.toString(), pauseMillis.milliseconds)

    // A one-shot body, such as a stream, is gone once sent.
    private fun Request.canBeSentAgain(): Boolean = body?.isOneShot() != true
}
