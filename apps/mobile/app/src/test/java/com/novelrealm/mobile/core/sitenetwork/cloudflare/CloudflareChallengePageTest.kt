package com.novelrealm.mobile.core.sitenetwork.cloudflare

import android.webkit.WebView
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.util.concurrent.Executor
import okhttp3.Cookie
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val PAGE = "https://novels.example/novel/1"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class CloudflareChallengePageTest {

    private val cookies = AndroidCookieJar().also { it.removeAll() }

    private var webView: WebView? = null

    // The main thread of the tests runs each task at once; once the page has loaded the challenge, the site gives the
    // clearance and the page finishes, as Cloudflare does when it lets the WebView through.
    private val mainThread = object : Executor {
        private var finished = false

        override fun execute(task: Runnable) {
            task.run()

            val view = webView ?: return

            if (finished) return

            finished = true
            cookies.saveFromResponse(ChallengedPage.url,
                listOfNotNull(Cookie.parse(ChallengedPage.url, "cf_clearance=solved")))
            shadowOf(view).webViewClient.onPageFinished(view, shadowOf(view).lastLoadedUrl)
        }
    }

    @Test
    fun theHiddenWebViewLoadsTheChallengeWithTheHeadersOfTheRequestButNotTheEncodingsOfOkHttp() {
        val webViews = HiddenWebView(RuntimeEnvironment.getApplication(), cookies) { "Default agent" }
        val newWebView = { request: Request -> webViews.create(request).also { webView = it } }
        val page = CloudflareChallengePage(ChallengedPage, clearance = null, newWebView, cookies)

        page.solve(mainThread)

        val loaded = shadowOf(webView)

        assertEquals(PAGE, loaded.lastLoadedUrl)
        assertEquals(mapOf("Referer" to "https://novels.example/", "User-Agent" to "Site agent"),
            loaded.lastAdditionalHttpHeaders)
    }
}

private val ChallengedPage = Request.Builder().url(PAGE)
    .header("Referer", "https://novels.example/")
    .header("User-Agent", "Site agent")
    .header("Accept-Encoding", "br,gzip")
    .build()
