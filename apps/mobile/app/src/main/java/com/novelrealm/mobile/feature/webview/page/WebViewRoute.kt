package com.novelrealm.mobile.feature.webview.page

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A page of a site, opened as its source would open it; [title] stands in the bar until the page has its own. */
@Serializable
data class WebViewRoute(val url: String, val title: String? = null) : NavKey

data class WebViewNavigation(val onBack: () -> Unit)
