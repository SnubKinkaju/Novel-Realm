package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.data.source.recorded
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.Headers.Companion.headersOf
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BASE_URL = "https://madara.test"
private const val PAGE_URL = "$BASE_URL/manga/the-lantern-keeper/"

class WpMangaViewsTest {

    @Test
    fun aPageThatCountsItsViewsSendsOneAsItsScriptDoes() {
        val sent = CountDownLatch(1)
        val stub = SiteStub {
            sent.countDown()
            SiteAnswer("1")
        }

        stub.client.sendViewCount(Jsoup.parse(recorded("madara/novel.html"), PAGE_URL), BASE_URL, headersOf())

        assertTrue(sent.await(5, TimeUnit.SECONDS))

        val request = stub.requests.single()
        val form = request.body as? FormBody
        val fields = (0 until (form?.size ?: 0)).associate { checkNotNull(form).name(it) to form.value(it) }

        assertEquals("/wp-admin/admin-ajax.php", request.url.encodedPath)
        assertEquals(PAGE_URL, request.header("Referer"))
        assertEquals(mapOf("action" to "manga_views", "manga" to "101", "chapter" to "", "nonce" to "a1b2c3"), fields)
    }

    @Test
    fun aPageWithoutTheScriptSendsNothing() {
        val stub = SiteStub { SiteAnswer("1") }

        stub.client.sendViewCount(Jsoup.parse("<p>No script</p>", PAGE_URL), BASE_URL, headersOf())

        assertEquals(0, stub.client.dispatcher.queuedCallsCount() + stub.client.dispatcher.runningCallsCount())
        assertEquals(emptyList<String>(), stub.paths)
    }
}
