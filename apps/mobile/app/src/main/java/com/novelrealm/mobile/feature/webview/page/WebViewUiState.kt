package com.novelrealm.mobile.feature.webview.page

import com.novelrealm.mobile.core.designsystem.notice.NrNotice

/**
 * The page the WebView shows, [url] and [title] following it from link to link, and what it is opened with: the
 * headers the source of [route]'s site sends, which only that site receives, and the user agent of the sites.
 * [challenge] is up while the page is a Cloudflare check.
 */
internal data class WebViewUiState(
    val route: WebViewRoute,
    val url: String,
    val title: String?,
    val headers: Map<String, String>,
    val userAgent: String,
    val challenge: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
)
