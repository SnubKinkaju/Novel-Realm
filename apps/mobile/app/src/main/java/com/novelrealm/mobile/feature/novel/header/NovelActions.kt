// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.header

import com.novelrealm.mobile.core.designsystem.button.HeaderActionSpec

/**
 * Mihon's row of actions under the header, which both novel pages show: the [heart] of the library and what a tap on
 * it does, [toggle], the reviews or the rating under [ratingLabel], and the WebView when the novel has a page there.
 */
internal data class NovelActions(val heart: HeaderActionSpec, val toggle: () -> Unit, val ratingLabel: String,
    val rate: () -> Unit, val rateEnabled: Boolean = true, val webView: (() -> Unit)? = null)
