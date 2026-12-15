package com.novelrealm.mobile.feature.reader.failure

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.siteFailure
import com.novelrealm.mobile.core.data.chaptertext.siteUrl
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.network.ApiResult

/** Why the site of the chapter's edition gave no text, and the page of the chapter there, which the WebView opens. */
data class ReaderSiteFailure(val failure: SiteFailure, val url: String?)

/** The failure of the site [this] carries, null for a failure of the server or of the network. */
fun ApiResult.Error.readerSiteFailure(): ReaderSiteFailure? = siteFailure?.let { ReaderSiteFailure(it, siteUrl) }

/**
 * What the reader says when the site of the chapter gave no text, as Mihon's reader error: why, a retry, and the page
 * of the chapter in the WebView, where the member can pass a check, sign in or see the site for themself.
 */
@Composable
fun siteFailurePhase(
    failure: ReaderSiteFailure,
    hasContent: Boolean,
    onRetry: () -> Unit,
    onOpenWebView: (String) -> Unit,
): NrPhase {
    val (title, detail) = failure.failure.words()
    val retry = NrMessageActionSpec(stringResource(R.string.common_retry), onRetry)
    val webView = failure.url?.let { url ->
        NrMessageActionSpec(stringResource(R.string.reader_site_open_webview_label), { onOpenWebView(url) },
            icon = Icons.Outlined.Public)
    }

    return NrPhase.Error(NrMessage(stringResource(title), stringResource(detail), retry, webView), hasContent)
}

private fun SiteFailure.words(): Pair<Int, Int> = when (this) {
    SiteFailure.LOCKED -> words(R.string.reader_site_locked_title, R.string.reader_site_locked_message)
    SiteFailure.CHALLENGE -> words(R.string.reader_site_challenge_title, R.string.reader_site_challenge_message)
    SiteFailure.RATE_LIMITED ->
        words(R.string.reader_site_rate_limited_title, R.string.reader_site_rate_limited_message)
    SiteFailure.NOT_FOUND -> words(R.string.reader_site_not_found_title, R.string.reader_site_not_found_message)
    SiteFailure.IMAGES_ONLY ->
        words(R.string.reader_site_images_only_title, R.string.reader_site_images_only_message)
    SiteFailure.DOWN -> words(R.string.reader_site_down_title, R.string.reader_site_down_message)
}

private fun words(@StringRes title: Int, @StringRes detail: Int) = title to detail
