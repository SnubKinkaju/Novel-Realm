package com.novelrealm.mobile.core.ui.siteerror

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.sitenetwork.sites.BrowserCheckException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import java.io.IOException

/**
 * What a screen says of a call to a site that failed: a check of the site and a pause are solved by the member, and an
 * HTTP status is named with the WebView to check the site in, as Mihon's ExceptionFormatter says it.
 */
fun siteErrorText(error: Throwable): UiText = when (error) {
    is CloudflareChallengeException,
    is CloudflareSolveException,
    is BrowserCheckException,
    -> UiText.Resource(R.string.error_site_cloudflare_message)
    is SiteRateLimitedException -> UiText.Resource(R.string.error_site_rate_limited_message)
    is SiteException -> error.httpCode?.let { UiText.Resource(R.string.error_site_http_message, listOf(it)) }
        ?: UiText.Resource(R.string.error_site_unreadable_message, listOf(error.host))
    is IOException -> UiText.Resource(R.string.error_site_connection_message)
    else -> UiText.Resource(R.string.error_site_failed_message)
}

/** Whether the WebView may get past [error] by hand, as a check of Cloudflare or Anubis. */
fun Throwable.solvedInWebView(): Boolean =
    this is CloudflareChallengeException || this is CloudflareSolveException || this is BrowserCheckException
