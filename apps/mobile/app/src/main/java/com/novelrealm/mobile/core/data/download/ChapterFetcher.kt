package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.chaptertext.SiteFailure
import com.novelrealm.mobile.core.data.chaptertext.retryAfter
import com.novelrealm.mobile.core.data.chaptertext.siteFailure
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The longest a run waits for a chapter to try again, as Mihon's downloader waits 2, 4, then 8 seconds. */
private val LONGEST_WAIT_IN_RUN = 8.seconds

/**
 * Reads the text of a queued chapter where the reader reads it, [texts]: from the site of its edition through the
 * client of the sites, which holds each host to its budget, or from the server.
 */
class ChapterFetcher(private val texts: ChapterTextSource) {

    suspend fun fetch(download: ChapterDownload): ApiResult<ChapterText> =
        texts.text(download.chapterId, download.summary())
}

/** What the list of its novel said of a queued chapter, as the text of a chapter is read from it. */
internal fun ChapterDownload.summary() = ChapterResponse(
    address = address,
    chapterNumber = chapterNumber,
    createdAt = publishedAt,
    editionId = editionId ?: novelId,
    id = chapterId,
    novelId = novelId,
    publishedAt = null,
    title = chapterTitle,
)

/**
 * How long a run waits after a chapter failed before it waits in the queue again, as Mihon's downloader waits between
 * the attempts at a page: 2, 4 then 8 seconds, and at least as long as the site asked. Null when no attempt can help,
 * a chapter locked, gone, made of images or behind a check only the member can pass: the chapter is in error at once.
 */
internal fun ApiResult<*>.retryDelay(attempts: Int): Duration? {
    val error = this as? ApiResult.Error
    val asked = error?.retryAfter ?: Duration.ZERO

    return when (error?.siteFailure) {
        SiteFailure.LOCKED, SiteFailure.NOT_FOUND, SiteFailure.IMAGES_ONLY, SiteFailure.CHALLENGE -> null
        SiteFailure.RATE_LIMITED -> maxOf(backoff(attempts), asked)
        SiteFailure.DOWN, null -> backoff(attempts)
    }
}

/**
 * The wait of the run before the next attempt of [item], whose attempt gave this failure, as Mihon's downloader waits
 * within a download; null when no attempt follows, or when the wait is longer than the run waits through.
 */
internal fun ApiResult<*>.waitInRun(item: ChapterDownload): Duration? =
    nextWait(item)?.takeIf { it <= LONGEST_WAIT_IN_RUN }

/**
 * The [DownloadQueue] once the attempt of [item] failed with [result]: the attempt counts unless the network was gone,
 * and the chapter goes to error once no attempt can help or none is left. A wait longer than the run waits through,
 * such as the hour a site asked for, holds the chapter and its site in the queue until it ends, from [now] in epoch
 * milliseconds, so that the site gives its place to the others and the run may end rather than hold its worker.
 */
internal fun DownloadQueue.afterFailure(item: ChapterDownload, result: ApiResult<*>, now: Long): DownloadQueue {
    val error = result as? ApiResult.Error
    val connection = error?.isConnectionFailure == true
    val failed = failed(item.chapterId, counted = !connection,
        final = !connection && result.retryDelay(item.attempts) == null, error?.reason)
    val held = result.nextWait(item)?.takeIf { it > LONGEST_WAIT_IN_RUN }

    return held?.let { failed.waits(item.chapterId, now + it.inWholeMilliseconds) } ?: failed
}

/** When the first pause a site asked for ends, in epoch milliseconds; null when no site holds one at [now]. */
fun DownloadQueue.waitsUntil(now: Long): Long? = items.filter { it.holdsItsSite(now) }.minOfOrNull { it.waitsUntil }

/** The chapter waiting again holds its site until [until], in epoch milliseconds: the pause the site asked for. */
internal fun DownloadQueue.waits(chapterId: Long, until: Long) = copy(items = items.map { item ->
    if (item.chapterId == chapterId && item.state == DownloadPhase.QUEUED) item.copy(waitsUntil = until) else item
})

internal fun ChapterDownload.holdsItsSite(now: Long) = state == DownloadPhase.QUEUED && waitsUntil > now

// No attempt follows a lost network, which costs none, a failure no attempt can help, or the last attempt.
private fun ApiResult<*>.nextWait(item: ChapterDownload): Duration? {
    val connection = (this as? ApiResult.Error)?.isConnectionFailure == true

    return retryDelay(item.attempts).takeUnless { connection || item.attempts + 1 >= MAX_ATTEMPTS }
}

private fun backoff(attempts: Int): Duration = (2L shl attempts).seconds
