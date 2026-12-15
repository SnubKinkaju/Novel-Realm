package com.novelrealm.mobile.core.data.source.wattpad

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/** The cookie whose value is the id of the language the site answers a search in. */
private const val LANGUAGE_COOKIE = "lang"

/** The domain of the site; its every host reads the cookie of the language. */
private const val SITE_DOMAIN = "wattpad.com"

/** The ids Wattpad gives the languages of its stories, by the language of a site file. */
private val LANGUAGE_IDS = mapOf("en" to 1, "fr" to 2)

/** The id of [language] on Wattpad; a language the source does not know yet has no source. */
internal fun wattpadLanguageId(language: String): Int =
    requireNotNull(LANGUAGE_IDS[language]) { "Wattpad has no language $language in this build" }

/** Whether [host] is one of Wattpad: `wattpad.com`, `www.wattpad.com` or another of its subdomains. */
internal fun isSiteHost(host: String): Boolean = host == SITE_DOMAIN || host.endsWith(".$SITE_DOMAIN")

/**
 * The cookies of [jar] with the cookie of the language set to [languageId] on the site. The site answers a search in
 * the language of that cookie, which it also sets after each listing it serves: in the jar the sites share, it holds
 * the language of the last listing, whichever source asked for it.
 */
internal class LanguageCookieJar(private val jar: CookieJar, private val languageId: Int) : CookieJar {

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = jar.saveFromResponse(url, cookies)

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val cookies = jar.loadForRequest(url)

        if (!isSiteHost(url.host)) return cookies

        val language = Cookie.Builder().name(LANGUAGE_COOKIE).value(languageId.toString()).hostOnlyDomain(url.host)
            .path("/").build()

        return cookies.filterNot { it.name == LANGUAGE_COOKIE } + language
    }
}
