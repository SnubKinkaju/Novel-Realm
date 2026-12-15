package com.novelrealm.mobile.core.sitenetwork.webview

import android.webkit.CookieManager
import com.novelrealm.mobile.testing.ScreenshotApplication
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val Site = "https://novels.example/novel/1".toHttpUrl()
private val Other = "https://other.example/".toHttpUrl()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class AndroidCookieJarTest {

    private val jar = AndroidCookieJar().also { it.removeAll() }

    private fun AndroidCookieJar.save(url: HttpUrl, vararg cookies: String) =
        saveFromResponse(url, cookies.mapNotNull { Cookie.parse(url, it) })

    // The cookies of the WebView are only expired, and Robolectric's keeps an expired one with an empty value.
    private fun AndroidCookieJar.live(url: HttpUrl): Map<String, String> =
        get(url).filter { it.value.isNotBlank() }.associate { it.name to it.value }

    @Test
    fun theCookiesASiteSetsRideOnItsNextRequests() {
        jar.save(Site, "session=abc", "cf_clearance=xyz")

        assertEquals(mapOf("session" to "abc", "cf_clearance" to "xyz"), jar.live(Site))
        assertEquals(emptyMap<String, String>(), jar.live(Other))
    }

    @Test
    fun aClearanceTheVisibleWebViewEarnedRidesOnTheNextRequestOfTheClient() {
        CookieManager.getInstance().setCookie(Site.toString(), "cf_clearance=earned; Path=/")

        assertEquals(listOf("cf_clearance=earned"), jar.loadForRequest(Site).map { "${it.name}=${it.value}" })
    }

    @Test
    fun removingByNameExpiresThoseCookiesWhereverTheyStand() {
        jar.save(Site, "session=abc", "cf_clearance=xyz")

        assertEquals(1, jar.remove(Site, listOf("cf_clearance"), 0))
        assertEquals(mapOf("session" to "abc"), jar.live(Site))
    }

    @Test
    fun removingWithoutNamesExpiresEveryCookieOfTheSite() {
        jar.save(Site, "session=abc", "cf_clearance=xyz")
        jar.save(Other, "theme=dark")

        assertEquals(2, jar.remove(Site))
        assertEquals(emptyMap<String, String>(), jar.live(Site))
        assertEquals(mapOf("theme" to "dark"), jar.live(Other))
        assertEquals(0, jar.remove("https://empty.example/".toHttpUrl()))
    }

    @Test
    fun removingAllForgetsEverySite() {
        jar.save(Site, "session=abc")
        jar.save(Other, "theme=dark")

        jar.removeAll()

        assertEquals(emptyMap<String, String>(), jar.live(Site))
        assertEquals(emptyMap<String, String>(), jar.live(Other))
    }
}
