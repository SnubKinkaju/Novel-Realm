package com.novelrealm.mobile.app.navigation.webview

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.webview.page.WebViewNavigation
import com.novelrealm.mobile.feature.webview.page.WebViewRoute
import com.novelrealm.mobile.feature.webview.page.WebViewScreen

/** The WebView of the sites, which the reader and Explorer open on a page a source could not read. */
internal fun EntryProviderScope<NavKey>.webViewDestinations(stack: RouteStack) {
    screen<WebViewRoute>(stack) { nav -> WebViewScreen(WebViewNavigation(nav.back)) }
}
