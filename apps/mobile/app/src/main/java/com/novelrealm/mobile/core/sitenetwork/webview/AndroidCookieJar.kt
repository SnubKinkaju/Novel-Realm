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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/AndroidCookieJar.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.webview

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * The cookies of the sites, kept by the system's `CookieManager`, so that the client of the sites and every WebView
 * share them: a Cloudflare clearance a WebView earns rides on the next request, and the cookies a site sets to the
 * client show in the WebView. The `CookieManager` keeps them on the disk by itself.
 */
class AndroidCookieJar : CookieJar {

    private val manager by lazy { CookieManager.getInstance() }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val address = url.toString()

        cookies.forEach { manager.setCookie(address, it.toString()) }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = get(url)

    fun get(url: HttpUrl): List<Cookie> {
        val cookies = manager.getCookie(url.toString())

        return if (cookies.isNullOrEmpty()) emptyList() else cookies.split(";").mapNotNull { Cookie.parse(url, it) }
    }

    /** Expires the cookies of [url] named in [cookieNames], or all of them, and tells how many it expired. */
    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        val address = url.toString()
        val cookies = manager.getCookie(address) ?: return 0

        return cookies.split(";")
            .map { it.substringBefore("=").trim() }
            .filter { cookieNames == null || it in cookieNames }
            .onEach { manager.setCookie(address, "$it=;Max-Age=$maxAge") }
            .count()
    }

    fun removeAll() {
        manager.removeAllCookies {}
    }
}
