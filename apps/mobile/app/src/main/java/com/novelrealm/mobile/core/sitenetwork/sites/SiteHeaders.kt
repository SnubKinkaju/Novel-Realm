package com.novelrealm.mobile.core.sitenetwork.sites

import com.novelrealm.mobile.core.sitenetwork.webview.toWebViewHeaders
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The headers each source sends its site, by host, so that the WebView screen opens a page as the source asks for it,
 * its user agent and referer included. Mihon's WebView resolves them from the source it is given; here the screen
 * knows only the address, and a source registers its headers when the engine builds it.
 */
class SiteHeaders {

    private val byHost = ConcurrentHashMap<String, Headers>()

    fun register(baseUrl: String, headers: Headers) {
        baseUrl.toHttpUrlOrNull()?.let { byHost[it.host] = headers }
    }

    /** The headers of the site of [url] a WebView may send, none for a site no source registered. */
    fun forWebView(url: String): Map<String, String> =
        url.toHttpUrlOrNull()?.let { byHost[it.host] }?.toWebViewHeaders().orEmpty()
}
