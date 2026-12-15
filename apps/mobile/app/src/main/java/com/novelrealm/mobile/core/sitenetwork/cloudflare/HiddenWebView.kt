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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/WebViewInterceptor.kt
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/util/system/DeviceUtil.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.cloudflare

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.core.content.ContextCompat
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import com.novelrealm.mobile.core.sitenetwork.webview.WebViewSupport
import com.novelrealm.mobile.core.sitenetwork.webview.setDefaultSettings
import com.novelrealm.mobile.core.sitenetwork.webview.setUserAgent
import okhttp3.Request

private const val SAMSUNG = "samsung"
private const val MIUI_VERSION_PROPERTY = "ro.miui.ui.version.name"

/**
 * Mihon's `WebViewInterceptor`, its WebView side: whether a WebView can be used, warmed once, and created with the user
 * agent of the request that met the challenge, since Cloudflare ties a clearance to the user agent that earned it.
 */
internal class HiddenWebView(
    private val context: Context,
    private val cookies: AndroidCookieJar,
    private val userAgent: () -> String,
) : ChallengeSolver {

    private val mainThread = ContextCompat.getMainExecutor(context)

    // Crashes on some devices (https://bugs.chromium.org/p/chromium/issues/detail?id=1279562): skipping it there only
    // makes the first WebView slower to start.
    private val warmUp = lazy {
        val crashes = isMiui() || (Build.VERSION.SDK_INT == Build.VERSION_CODES.S && isSamsung())

        if (!crashes) runCatching { WebSettings.getDefaultUserAgent(context) }
    }

    override fun prepare(): Boolean {
        if (!WebViewSupport.isAvailable(context)) return false

        warmUp.value

        return true
    }

    override fun solve(request: Request, clearance: String?) =
        CloudflareChallengePage(request, clearance, ::create, cookies).solve(mainThread)

    fun create(request: Request): WebView = WebView(context).apply {
        setDefaultSettings()
        // Chromium falls back to its own user agent when it is given an empty one.
        setUserAgent(request.header("User-Agent") ?: userAgent())
    }
}

private fun isSamsung(): Boolean = Build.MANUFACTURER.equals(SAMSUNG, ignoreCase = true)

@SuppressLint("PrivateApi")
private fun isMiui(): Boolean = runCatching {
    Class.forName("android.os.SystemProperties").getDeclaredMethod("get", String::class.java)
        .invoke(null, MIUI_VERSION_PROPERTY) as? String
}.getOrNull().isNullOrEmpty().not()
