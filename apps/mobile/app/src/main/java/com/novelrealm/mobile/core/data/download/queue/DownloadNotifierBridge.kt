package com.novelrealm.mobile.core.data.download.queue

/** Why the downloader stopped or warns, which Mihon's downloader says in a sentence of its own. */
enum class DownloadWarning { NO_NETWORK, NO_WIFI, LARGE_QUEUE }

/** What went wrong with a chapter: no folder, no space left, the site's failure (in [Download.failure]) or another. */
enum class DownloadProblem { NO_FOLDER, NO_SPACE, SITE, UNKNOWN }

/** A chapter that failed, or a failure of the downloader itself when [download] is null. */
data class DownloadError(val problem: DownloadProblem, val download: Download?, val detail: String? = null)

/**
 * What the downloader tells the member, as Mihon's Downloader calls its DownloadNotifier: the notifications on the
 * device, a recording in the tests.
 */
interface DownloadNotifierBridge {
    fun onProgressChange(download: Download)

    fun onPaused()

    fun onComplete()

    fun onWarning(warning: DownloadWarning)

    fun onError(error: DownloadError)

    fun dismissProgress()
}
