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

import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteException
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import com.novelrealm.mobile.core.sitenetwork.webview.WebViewSupport
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.Request

private const val SOLVE_TIMEOUT_SECONDS = 30L
private const val BRIDGE = "novelrealm"
private const val INTERACTIVE_BEGIN = "interactiveBegin"
private const val CHALLENGE_FAILED = "fail"

// The challenge page posts its progress to the window; the listener forwards the events to the app's bridge.
private val LISTENER_SCRIPT = """
    addEventListener("message", ({data}) => {
        if (data?.source === "cloudflare-challenge") {
            $BRIDGE?.postMessage(data.event);
        }
    })
""".trimIndent()

/**
 * One attempt at a challenge in a hidden WebView, Mihon's `resolveWithWebView`: the page loads with the request's
 * headers, the encodings of the HTTP stack left out, until the cookies hold a clearance other than [clearance], the
 * page reports a failure or an interactive challenge, or 30 seconds pass. The WebView, made by [newWebView], lives on
 * the main thread; [solve] blocks the thread of the request, since OkHttp's interceptors are synchronous.
 */
internal class CloudflareChallengePage(
    private val request: Request,
    private val clearance: String?,
    private val newWebView: (Request) -> WebView,
    private val cookies: AndroidCookieJar,
) {

    private val latch = CountDownLatch(1)

    // A WebView can only load a page with GET, and loading the address of another method usually reaches an endpoint
    // that answers GET without a challenge. The clearance covers the whole site, so it is earned on its root page.
    private val challengeUrl = if (request.method == "GET") request.url.toString() else
        request.url.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()

    private var webView: WebView? = null
    private var listener: ScriptHandler? = null

    @Volatile private var challengeFound = false
    @Volatile private var bypassed = false
    @Volatile private var failed = false
    @Volatile private var interactive = false
    @Volatile private var rendererGone = false

    fun solve(mainThread: Executor) {
        mainThread.execute(::open)
        latch.await(SOLVE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        mainThread.execute(::close)

        if (bypassed) return

        // A clearance from a failed challenge would only be rejected again.
        cookies.remove(request.url, CLEARANCE_COOKIES, 0)

        throw failure()
    }

    private fun failure(): SiteException {
        val url = request.url.toString()

        return when {
            interactive -> CloudflareChallengeException(url)
            WebViewSupport.isOutdated() ->
                CloudflareSolveException(url, CloudflareSolveException.Reason.WEBVIEW_OUTDATED)
            else -> CloudflareSolveException(url, CloudflareSolveException.Reason.FAILED)
        }
    }

    private fun open() {
        val page = newWebView(request).also { webView = it }

        listen(page)
        page.webViewClient = ChallengeClient()
        page.loadUrl(challengeUrl, challengeHeaders(request))
    }

    // Lint finds the check of a feature only in the condition around the calls that need it, so it is written out.
    private fun listen(page: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)) {
            // An isolated world keeps the bridge out of the page's reach.
            val world = WebViewCompat.getExecutionWorld(page, BRIDGE)
            val origins = setOf(request.url.origin())

            WebViewCompat.addWebMessageListener(page, BRIDGE, origins, world) { _, message, _, isMainFrame, _ ->
                if (isMainFrame) message.data?.let(::onChallengeEvent)
            }

            listener = WebViewCompat.addJavaScriptOnEvent(page, LISTENER_SCRIPT,
                WebViewCompat.INJECTION_EVENT_DOCUMENT_START, origins, world)
        } else {
            page.addJavascriptInterface(Bridge(), BRIDGE)
        }
    }

    private fun onChallengeEvent(event: String) {
        when (event) {
            // The challenge cannot be solved without the member: stop at once.
            INTERACTIVE_BEGIN -> {
                interactive = true
                latch.countDown()
            }
            CHALLENGE_FAILED -> {
                failed = true
                latch.countDown()
            }
        }
    }

    private fun close() {
        val page = webView ?: return

        // Only destroy can be called on a WebView whose renderer is gone.
        if (!rendererGone) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)) {
                WebViewCompat.removeWebMessageListener(page, WebViewCompat.getExecutionWorld(page, BRIDGE), BRIDGE)
            } else {
                page.removeJavascriptInterface(BRIDGE)
            }

            listener?.remove()
            page.stopLoading()
        }

        page.destroy()
    }

    private inner class Bridge {
        @JavascriptInterface
        fun postMessage(event: String) = onChallengeEvent(event)
    }

    private inner class ChallengeClient : WebViewClient() {

        override fun onPageFinished(view: WebView, url: String) {
            if (!failed && cookies.isCleared(request.url, clearance)) {
                bypassed = true
                latch.countDown()
            }

            if (url != challengeUrl) return

            // The first page did not hold the challenge after all.
            when {
                !challengeFound -> latch.countDown()
                !isolatedWorld() -> view.evaluateJavascript(LISTENER_SCRIPT, null)
            }
        }

        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
            if (request?.isForMainFrame != true) return

            val challenge = response?.responseHeaders?.get(MITIGATED_HEADER) == CHALLENGE

            if (challenge) challengeFound = true else latch.countDown()
        }

        // Not handling it kills the app; failing the solve is enough.
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            rendererGone = true
            latch.countDown()

            return true
        }
    }
}

// Whether the bridge lives in an isolated world of the page, where the page cannot reach it.
private fun isolatedWorld(): Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)

// An origin rule without a port only matches the scheme's default one.
private fun HttpUrl.origin(): String =
    if (port == HttpUrl.defaultPort(scheme)) "$scheme://$host" else "$scheme://$host:$port"
