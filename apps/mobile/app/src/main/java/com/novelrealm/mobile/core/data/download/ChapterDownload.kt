// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import kotlinx.serialization.Serializable

/** Where a chapter stands, as Mihon's Download.State: the four states of its indicator, and a failure. */
enum class DownloadPhase { NOT_DOWNLOADED, QUEUED, DOWNLOADING, DOWNLOADED, ERROR }

/** A chapter in the queue, with what the queue screen shows of it without asking the server. */
@Serializable
data class ChapterDownload(
    val novelId: Long,
    val novelTitle: String,
    val chapterId: Long,
    val chapterNumber: Int,
    val chapterTitle: String,
    /** When the server published the chapter, in ISO 8601, which the queue sorts by; empty for an older queue. */
    val publishedAt: String = "",
    val state: DownloadPhase = DownloadPhase.QUEUED,
    /** From 0 to 100 while it downloads; 0 when the length of the chapter is unknown. */
    val progress: Int = 0,
    /** The failed attempts so far; the queue gives up after [MAX_ATTEMPTS]. */
    val attempts: Int = 0,
    /** The edition the chapter is read from; null for a queue of a version before the editions, the first one. */
    val editionId: Long? = null,
    /** The address of the chapter on the site of its edition, when the server knows it. */
    val address: String? = null,
    /** The site of the edition, which has a queue of its own; empty for an older queue. */
    val source: String = "",
    /** Why the last attempt failed, the reason of its error such as a code of a site failure; null when unknown. */
    val failure: String? = null,
    /**
     * Until when, in epoch milliseconds, the chapter and the other chapters of its site wait for the pause the site
     * asked for; 0 when the site asked for none.
     */
    val waitsUntil: Long = 0L,
)

/** What the indicator of a chapter shows: its state, and its progress while it downloads. */
data class ChapterDownloadStatus(val state: DownloadPhase, val progress: Int = 0) {
    companion object {
        val NotDownloaded = ChapterDownloadStatus(DownloadPhase.NOT_DOWNLOADED)
        val Downloaded = ChapterDownloadStatus(DownloadPhase.DOWNLOADED)
    }
}

/** Why the queue waits without downloading, as the warnings of Mihon's downloader. */
enum class DownloadWait { NO_NETWORK, NO_WIFI }

const val MAX_ATTEMPTS = 3

/**
 * How a run of the queue ended: emptied, paused by the user, stopped to wait for the network it needs, or [HELD] with
 * only chapters whose sites asked the app to pause left, which a run downloads once the first pause is over.
 */
enum class DownloadRun { DONE, PAUSED, WAITING, HELD }

/** The novel the chapters belong to, as the queue and the novel page of the device need it. */
data class DownloadRequest(val novel: NovelDetailResponse, val chapters: List<ChapterResponse>)

internal fun ChapterResponse.toDownload(novel: NovelDetailResponse) = ChapterDownload(
    novelId = novelId,
    novelTitle = novel.title,
    chapterId = id,
    chapterNumber = chapterNumber,
    chapterTitle = title,
    publishedAt = createdAt,
    editionId = editionId,
    address = address,
    source = novel.editions.firstOrNull { it.id == editionId }?.source.orEmpty(),
)

/** The chapters in error that were not in [before]: those the queue just gave up on. */
fun DownloadQueue.failedSince(before: DownloadQueue): List<ChapterDownload> {
    val known = before.items.filter { it.state == DownloadPhase.ERROR }.mapTo(HashSet()) { it.chapterId }

    return items.filter { it.state == DownloadPhase.ERROR && it.chapterId !in known }
}
