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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/util/system/WebViewUtil.kt
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/NetworkPreferences.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.sites

import java.util.concurrent.atomic.AtomicInteger

/**
 * The user agent the sites see, from the client and from every WebView alike, since Cloudflare ties a clearance to the
 * user agent that earned it: the member's own string when they set one, else Mihon's default, Chrome on Android with
 * the major version of the system's WebView. That version never goes under a floor, so that an old WebView does not
 * present an old Chrome that Cloudflare refuses; the index of the extensions moves the floor without an app release.
 */
class SiteUserAgent(private val webViewVersion: () -> Int?, private val chosen: () -> String? = { null }) {

    private val chromeVersionFloor = AtomicInteger(BUILT_IN_CHROME_FLOOR)

    /** The floor the index of the extensions gives; a version that is not positive is ignored. */
    fun setChromeVersionFloor(version: Int) {
        if (version > 0) chromeVersionFloor.set(version)
    }

    fun default(): String {
        val chrome = maxOf(webViewVersion() ?: 0, chromeVersionFloor.get())

        return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/$chrome.0.0.0 Mobile Safari/537.36"
    }

    fun current(): String = chosen()?.trim()?.takeIf { it.isNotEmpty() } ?: default()

    companion object {
        /** Mihon's floor, until the index of the extensions gives its own. */
        const val BUILT_IN_CHROME_FLOOR = 149
    }
}
