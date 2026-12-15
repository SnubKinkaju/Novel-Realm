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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/CloudflareInterceptor.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.cloudflare

import android.content.Context
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException.Reason
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import com.novelrealm.mobile.core.sitenetwork.webview.toWebViewHeaders
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

internal const val MITIGATED_HEADER = "cf-mitigated"
internal const val CHALLENGE = "challenge"
internal val CLEARANCE_COOKIES = listOf("cf_clearance")
private val CLOUDFLARE_SERVERS = setOf("cloudflare-nginx", "cloudflare")
private const val ACCEPT_ENCODING = "Accept-Encoding"

/** What gets a clearance for a request that met a challenge: the hidden WebView in the app, a fake in the tests. */
internal interface ChallengeSolver {

    /** Whether a challenge can be solved on this device, getting ready for it if so. */
    fun prepare(): Boolean

    /** Returns once a clearance other than [clearance] is in the cookies, or throws a `SiteException` telling why. */
    fun solve(request: Request, clearance: String?)
}

/**
 * Gets past Cloudflare's challenges as Mihon does: a challenge is met, a hidden WebView earns the clearance cookie in
 * the cookies the client shares with it, and the request leaves again. One challenge is solved at a time for a host,
 * and the requests to that host wait for it rather than each opening a WebView of their own. A challenge the WebView
 * cannot solve alone fails with a `SiteException` naming the address, for the screen to open it in the WebView.
 */
class CloudflareInterceptor internal constructor(
    private val cookies: AndroidCookieJar,
    private val solver: ChallengeSolver,
    private val log: (String) -> Unit = {},
) : Interceptor {

    constructor(context: Context, cookies: AndroidCookieJar, userAgent: () -> String, log: (String) -> Unit) :
        this(cookies, HiddenWebView(context, cookies, userAgent), log)

    private val hostLocks = ConcurrentHashMap<String, ReentrantReadWriteLock>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val lock = hostLocks.computeIfAbsent(request.url.host) { ReentrantReadWriteLock() }

        val (response, clearance) = lock.read {
            val response = chain.proceed(request)

            if (!isChallenge(response)) return response

            response to cookies.clearance(request.url)
        }

        // write releases the read hold of a request made from within another to the same host, such as a source
        // refreshing a token, which would otherwise wait on itself.
        lock.write {
            response.close()

            // Another request may have solved the challenge while this one waited.
            if (!cookies.isCleared(request.url, clearance)) solve(request, clearance)
        }

        return chain.proceed(request)
    }

    private fun solve(request: Request, clearance: String?) {
        if (!solver.prepare()) {
            throw CloudflareSolveException(request.url.toString(), Reason.WEBVIEW_MISSING)
        }

        cookies.remove(request.url, CLEARANCE_COOKIES, 0)
        log("Cloudflare challenge on ${request.url.host}: solving it in the hidden WebView")

        // OkHttp hands only an IOException to the callback of an asynchronous call: anything else would kill the app.
        runCatching { solver.solve(request, clearance) }.onSuccess {
            log("Cloudflare challenge on ${request.url.host}: solved")
        }.getOrElse { failure ->
            log("Cloudflare challenge on ${request.url.host}: not solved, $failure")

            throw when (failure) {
                is IOException, !is Exception -> failure
                else -> CloudflareSolveException(request.url.toString(), Reason.FAILED, failure)
            }
        }
    }
}

/**
 * The official way to detect a challenge: https://developers.cloudflare.com/cloudflare-challenges/challenge-types/
 * challenge-pages/detect-response/
 */
internal fun isChallenge(response: Response): Boolean =
    response.header(MITIGATED_HEADER) == CHALLENGE && response.header("Server") in CLOUDFLARE_SERVERS

/**
 * The headers the hidden WebView loads a challenge with: those of the request, as Mihon's, but for the encodings.
 * Our Brotli interceptor runs ahead of this one and writes `Accept-Encoding: br,gzip` into the request this one sees;
 * Mihon's client adds no Brotli interceptor at the commit ported, so its request reaches this point without the
 * header, OkHttp adding gzip only once on the network. Chromium announces its own encodings; a page asked with
 * OkHttp's list instead is one Cloudflare sees through, and answers with an interactive challenge.
 */
internal fun challengeHeaders(request: Request): Map<String, String> =
    request.headers.toWebViewHeaders().filterKeys { !it.equals(ACCEPT_ENCODING, ignoreCase = true) }

internal fun AndroidCookieJar.clearance(url: HttpUrl): String? =
    get(url).firstOrNull { it.name in CLEARANCE_COOKIES }?.value

/** Whether a clearance other than [previous] has landed in the cookies of [url]. */
internal fun AndroidCookieJar.isCleared(url: HttpUrl, previous: String?): Boolean {
    val clearance = clearance(url)

    return !clearance.isNullOrBlank() && clearance != previous
}
