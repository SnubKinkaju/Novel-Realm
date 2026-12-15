package com.novelrealm.mobile.core.sitenetwork.sites

import okhttp3.Headers.Companion.headersOf
import org.junit.Assert.assertEquals
import org.junit.Test

class SiteHeadersTest {

    @Test
    fun aPageOfASiteOpensWithTheHeadersItsSourceRegistered() {
        val headers = SiteHeaders()

        headers.register("https://novels.example/library", headersOf("User-Agent", "Source agent", "Referer",
            "https://novels.example/"))

        assertEquals(mapOf("User-Agent" to "Source agent", "Referer" to "https://novels.example/"),
            headers.forWebView("https://novels.example/novel/1"))
    }

    @Test
    fun aPageOfAnotherSiteOrNoAddressOpensWithNone() {
        val headers = SiteHeaders()

        headers.register("https://novels.example/", headersOf("Referer", "https://novels.example/"))
        headers.register("not an address", headersOf("Referer", "nowhere"))

        assertEquals(emptyMap<String, String>(), headers.forWebView("https://other.example/"))
        assertEquals(emptyMap<String, String>(), headers.forWebView("not an address"))
    }
}
