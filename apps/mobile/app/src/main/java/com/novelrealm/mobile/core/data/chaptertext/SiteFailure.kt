package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.mobile.core.data.source.catalogue.ChapterTextException
import com.novelrealm.mobile.core.data.source.http.HttpException
import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.sitenetwork.sites.BrowserCheckException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import java.io.IOException
import java.net.HttpURLConnection.HTTP_GONE
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val URL_ARG = "url"
private const val RETRY_AFTER_ARG = "retryAfterSeconds"

/**
 * Why the site of an edition gave no text for a chapter, in words the reader can act on. It rides in the reason of an
 * [ApiResult.Error], beside the page of the site the WebView opens, so that the seam keeps the results of the server.
 */
enum class SiteFailure(val code: String) {
    /** The site withholds the text: a premium or time-limited chapter, which the member may unlock on the site. */
    LOCKED("SITE_CHAPTER_LOCKED"),

    /** Cloudflare, or another check of the site such as Anubis, asks for what only the WebView can pass. */
    CHALLENGE("SITE_CHALLENGE"),

    /** The site asked the app to slow down for longer than one request waits. */
    RATE_LIMITED("SITE_RATE_LIMITED"),

    /** The site does not have the chapter, or no longer has its text. */
    NOT_FOUND("SITE_CHAPTER_NOT_FOUND"),

    /** The chapter is made of images, which the reader of text does not show and the WebView does. */
    IMAGES_ONLY("SITE_CHAPTER_IMAGES_ONLY"),

    /** The site failed: an error status, or a page its source could not read. */
    DOWN("SITE_DOWN"),
}

val ApiResult.Error.siteFailure: SiteFailure? get() = SiteFailure.entries.firstOrNull { it.code == reason }

/** The page of the site where the member can see, or get past, what [siteFailure] says. */
val ApiResult.Error.siteUrl: String? get() = args[URL_ARG]

/** How long the site asked the app to wait, when it said. */
val ApiResult.Error.retryAfter: Duration? get() = args[RETRY_AFTER_ARG]?.toLongOrNull()?.seconds

/** The failure [failure] at the page [url] of the site; [detail] says more of it, for the logs. */
fun siteError(
    failure: SiteFailure,
    url: String?,
    detail: String? = null,
    retryAfter: Duration? = null,
): ApiResult.Error {
    val args = listOfNotNull(url?.let { URL_ARG to it }, retryAfter?.let { RETRY_AFTER_ARG to "${it.inWholeSeconds}" })
    val message = listOfNotNull(failure.code, detail).joinToString(": ")

    return ApiResult.Error(null, message, ApiErrorKind.Http, reason = failure.code, args = args.toMap())
}

/**
 * What a failure of a source says to the reader, [page] being the chapter on the site. A failure of the network that
 * the site did not cause, such as a lost connection, stays one: the reader then shows the device offline.
 */
internal fun IOException.toSiteError(page: String?): ApiResult.Error {
    if (this !is SiteException) return ApiResult.Error(null, message.orEmpty())

    return siteError(failure(), page ?: url, message, (this as? SiteRateLimitedException)?.retryAfter)
}

private fun SiteException.failure(): SiteFailure = when (this) {
    is ChapterTextException.Locked -> SiteFailure.LOCKED
    is ChapterTextException.Missing -> SiteFailure.NOT_FOUND
    is ChapterTextException.ImagesOnly -> SiteFailure.IMAGES_ONLY
    is CloudflareChallengeException, is CloudflareSolveException, is BrowserCheckException -> SiteFailure.CHALLENGE
    is SiteRateLimitedException -> SiteFailure.RATE_LIMITED
    is HttpException -> if (code == HTTP_NOT_FOUND || code == HTTP_GONE) SiteFailure.NOT_FOUND else SiteFailure.DOWN
    else -> SiteFailure.DOWN
}
