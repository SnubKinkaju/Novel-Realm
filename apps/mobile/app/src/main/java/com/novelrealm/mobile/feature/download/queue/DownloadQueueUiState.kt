// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.download.queue

import com.novelrealm.mobile.core.data.download.ChapterDownload
import com.novelrealm.mobile.core.data.download.DownloadQueue
import com.novelrealm.mobile.core.data.download.DownloadWait

/** The orders of Mihon's sort menu: by date of publication, newest or oldest first, or by chapter number. */
enum class QueueSort { NEWEST, OLDEST, NUMBER_ASCENDING, NUMBER_DESCENDING }

data class DownloadQueueUiState(
    val queue: DownloadQueue = DownloadQueue(),
    /** Whether a run downloads now: the button then pauses, and resumes otherwise, as Mihon's. */
    val running: Boolean = false,
    val waiting: DownloadWait? = null,
) {
    val items: List<ChapterDownload> get() = queue.items

    val isEmpty: Boolean get() = queue.items.isEmpty()

    /** Mihon's button pauses a downloader that runs, which a queue that waits for its network is not. */
    val canPause: Boolean get() = !queue.paused && (running || waiting == null)
}

/** The ids of the queue in the order [sort] gives, which Mihon applies to the whole queue of a source. */
fun List<ChapterDownload>.sortedFor(sort: QueueSort): List<Long> = when (sort) {
    QueueSort.NEWEST -> sortedByDescending { it.publishedAt }
    QueueSort.OLDEST -> sortedBy { it.publishedAt }
    QueueSort.NUMBER_ASCENDING -> sortedBy { it.chapterNumber }
    QueueSort.NUMBER_DESCENDING -> sortedByDescending { it.chapterNumber }
}.map { it.chapterId }
