package com.novelrealm.mobile.core.sitenetwork.webview

import okhttp3.Headers.Companion.headersOf
import org.junit.Assert.assertEquals
import org.junit.Test

class WebViewHeadersTest {

    @Test
    fun theHeadersChromiumRefusesAreLeftOut() {
        val headers = headersOf(
            "User-Agent", "Source agent",
            "Host", "novels.example",
            "Content-Length", "0",
            "Origin", "https://novels.example",
            "Proxy-Authorization", "secret",
            "Set-Cookie", "a=b",
            "Referer", "https://novels.example/",
        )

        assertEquals(mapOf("User-Agent" to "Source agent", "Referer" to "https://novels.example/"),
            headers.toWebViewHeaders())
    }

    @Test
    fun aConnectionUpgradeIsLeftOutButNotAnotherConnection() {
        assertEquals(emptyMap<String, String>(), headersOf("Connection", "Upgrade").toWebViewHeaders())
        assertEquals(mapOf("Connection" to "keep-alive"), headersOf("Connection", "keep-alive").toWebViewHeaders())
    }

    @Test
    fun theFirstValueOfAHeaderIsKept() {
        assertEquals(mapOf("Accept" to "text/html"),
            headersOf("Accept", "text/html", "Accept", "application/json").toWebViewHeaders())
    }
}
