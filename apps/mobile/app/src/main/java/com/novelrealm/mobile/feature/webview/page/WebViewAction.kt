package com.novelrealm.mobile.feature.webview.page

internal sealed interface WebViewAction {
    /** The WebView went to [url]; [title] is null until the page names itself. */
    data class PageChanged(val url: String, val title: String?) : WebViewAction

    data class PageChecked(val challenge: Boolean) : WebViewAction

    data object ClearCookies : WebViewAction

    data class NoticeShown(val id: String) : WebViewAction
}
