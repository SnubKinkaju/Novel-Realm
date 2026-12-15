package com.novelrealm.mobile.core.data.source.wattpad

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val SEARCH = "https://www.wattpad.com/api/v3/stories?query=amour".toHttpUrl()

/** A jar that holds what the site last set, as the jar the sites share does. */
private class KeptCookies : CookieJar {

    val saved = mutableListOf<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        saved += cookies
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = saved.filter { it.matches(url) }
}

private fun cookie(name: String, value: String): Cookie =
    Cookie.Builder().name(name).value(value).domain("wattpad.com").path("/").build()

class LanguageCookieJarTest {

    @Test
    fun theLanguageOfTheSourceReplacesTheOneTheSiteLastSet() {
        val shared = KeptCookies().apply { saved += listOf(cookie("lang", "1"), cookie("wp_id", "visitor")) }

        val sent = LanguageCookieJar(shared, languageId = 2).loadForRequest(SEARCH)

        assertEquals(listOf("wp_id=visitor", "lang=2"), sent.map { "${it.name}=${it.value}" })
    }

    @Test
    fun anotherSiteGetsTheCookiesOfTheJarAlone() {
        val shared = KeptCookies().apply { saved += cookie("lang", "1") }
        val jar = LanguageCookieJar(shared, languageId = 2)

        val elsewhere = jar.loadForRequest("https://img.example.org/cover.jpg".toHttpUrl())
        val lookalike = jar.loadForRequest("https://notwattpad.com/story/1".toHttpUrl())

        assertEquals(emptyList<Cookie>(), elsewhere)
        assertEquals(emptyList<Cookie>(), lookalike)
    }

    @Test
    fun theCookiesTheSiteSetsGoToTheSharedJar() {
        val shared = KeptCookies()

        LanguageCookieJar(shared, languageId = 2).saveFromResponse(SEARCH, listOf(cookie("lang", "1")))

        assertEquals(listOf("lang=1"), shared.saved.map { "${it.name}=${it.value}" })
    }

    @Test
    fun theLanguagesOfTheSiteFilesHaveTheIdsOfWattpad() {
        val unknown = runCatching { wattpadLanguageId("xx") }.exceptionOrNull()

        assertEquals(1, wattpadLanguageId("en"))
        assertEquals(2, wattpadLanguageId("fr"))
        assertTrue(unknown is IllegalArgumentException)
    }
}
