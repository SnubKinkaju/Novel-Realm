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
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.webview

import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

private val GREASEY_CHARS = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
private val GREASED_VERSIONS = listOf("8", "99", "24")
private val BRAND_ORDERS = listOf(
    intArrayOf(0, 1, 2),
    intArrayOf(0, 2, 1),
    intArrayOf(1, 0, 2),
    intArrayOf(1, 2, 0),
    intArrayOf(2, 0, 1),
    intArrayOf(2, 1, 0),
)

private val CHROME_VERSION = """Chrome/(\d+)(\.[\d.]+)?""".toRegex()
private const val CHROME_BRANDS = 3
private const val REDUCED_VERSION_SUFFIX = ".0.0.0"

/** One brand of the `Sec-CH-UA` client hints: its name, its major version and its full version. */
internal data class BrandVersion(val brand: String, val major: String, val full: String)

/**
 * Sets the user agent along with the matching user agent metadata, which Chromium uses to fill the `Sec-CH-UA` client
 * hints. Without it the hints keep advertising the real WebView brand and version, contradicting the user agent that
 * Cloudflare tied the clearance to.
 */
fun WebView.setUserAgent(userAgent: String) {
    settings.userAgentString = userAgent

    val version = CHROME_VERSION.find(userAgent) ?: return

    // The check itself reads the WebView package, which a device updating its WebView may not have at hand.
    runCatching {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            val metadata = WebSettingsCompat.getUserAgentMetadata(settings)

            WebSettingsCompat.setUserAgentMetadata(settings, metadata.withChrome(version))
        }
    }
}

/** This metadata with the brands and the full version of the Chrome that [version], read in a user agent, names. */
private fun UserAgentMetadata.withChrome(version: MatchResult): UserAgentMetadata {
    val major = version.groupValues[1]
    // Chrome reduces the user agent to "<major>.0.0.0", but its client hints keep the exact version.
    val full = fullVersion?.takeIf { it.substringBefore('.') == major }
        ?: (major + version.groupValues[2].ifEmpty { REDUCED_VERSION_SUFFIX })
    val brands = chromeBrandVersions(major.toInt(), full).map { (brand, brandMajor, brandFull) ->
        UserAgentMetadata.BrandVersion.Builder().setBrand(brand).setMajorVersion(brandMajor).setFullVersion(brandFull)
            .build()
    }

    return UserAgentMetadata.Builder(this).setBrandVersionList(brands).setFullVersion(full).build()
}

/**
 * The brands Chrome [major] sends, in Chrome's order. Chromium derives the GREASE brand, its version and the order
 * from the major version (`GenerateBrandVersionList` in components/embedder_support/user_agent_utils.cc), so they
 * cannot be the engine's.
 */
internal fun chromeBrandVersions(major: Int, fullVersion: String): List<BrandVersion> {
    val greaseVersion = GREASED_VERSIONS[major % GREASED_VERSIONS.size]
    val first = GREASEY_CHARS[major % GREASEY_CHARS.size]
    val second = GREASEY_CHARS[(major + 1) % GREASEY_CHARS.size]
    val order = BRAND_ORDERS[major % BRAND_ORDERS.size]
    val brands = arrayOfNulls<BrandVersion>(CHROME_BRANDS)
    val greaseBrand = "Not${first}A${second}Brand"

    brands[order[0]] = BrandVersion(greaseBrand, greaseVersion, "$greaseVersion$REDUCED_VERSION_SUFFIX")
    brands[order[1]] = BrandVersion("Chromium", "$major", fullVersion)
    brands[order[2]] = BrandVersion("Google Chrome", "$major", fullVersion)

    return brands.filterNotNull()
}
