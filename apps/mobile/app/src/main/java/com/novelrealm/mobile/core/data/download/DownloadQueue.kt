// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** How many chapters download at once. */
const val PARALLEL_DOWNLOADS = 3

/**
 * The queue of downloads as an immutable value, every change a new queue: Mihon's Downloader keeps the same states.
 * A chapter waits ([DownloadPhase.QUEUED]), downloads, then leaves the queue once on the device; one that failed
 * [MAX_ATTEMPTS] times stays in [DownloadPhase.ERROR] until the queue resumes. A paused queue starts nothing.
 */
data class DownloadQueue(val items: List<ChapterDownload> = emptyList(), val paused: Boolean = false) {

    val running: List<ChapterDownload> get() = items.filter { it.state == DownloadPhase.DOWNLOADING }

    /** Whether the engine has something to do: a chapter waiting or downloading in a queue not paused. */
    val hasWork: Boolean get() = !paused && items.any { it.state.isActive }

    /** Whether a chapter of the novel still waits or downloads: its batch has not ended. */
    fun hasActive(novelId: Long): Boolean = items.any { it.novelId == novelId && it.state.isActive }

    /** The chapters already in the queue are left where they are; a failed one among them is tried again. */
    fun enqueue(downloads: List<ChapterDownload>): DownloadQueue {
        val asked = downloads.map { it.chapterId }.toSet()
        val queued = items.map { it.chapterId }.toSet()
        val fresh = downloads.distinctBy { it.chapterId }.filterNot { it.chapterId in queued }
            .map { it.copy(state = DownloadPhase.QUEUED, progress = 0, attempts = 0) }
        val retried = items.map { item ->
            if (item.chapterId in asked && item.state == DownloadPhase.ERROR) {
                item.copy(state = DownloadPhase.QUEUED, attempts = 0)
            } else {
                item
            }
        }

        return copy(items = retried + fresh)
    }

    /** The next chapters to start, in the order of the queue, so that at most [limit] download at once. */
    fun nextToStart(limit: Int = PARALLEL_DOWNLOADS): List<ChapterDownload> {
        if (paused) return emptyList()

        val free = (limit - running.size).coerceAtLeast(0)

        return items.filter { it.state == DownloadPhase.QUEUED }.take(free)
    }

    fun started(chapterId: Long) = change(chapterId) { it.copy(state = DownloadPhase.DOWNLOADING, progress = 0) }

    fun progressed(chapterId: Long, percent: Int) = change(chapterId) {
        if (it.state == DownloadPhase.DOWNLOADING) it.copy(progress = percent.coerceIn(0, COMPLETE)) else it
    }

    fun completed(chapterId: Long) = copy(items = items.filterNot { it.chapterId == chapterId })

    /** A failure the server gave counts as an attempt; a network gone does not, the chapter just waits again. */
    fun failed(chapterId: Long, counted: Boolean) = change(chapterId) { item ->
        val attempts = if (counted) item.attempts + 1 else item.attempts
        val state = if (attempts >= MAX_ATTEMPTS) DownloadPhase.ERROR else DownloadPhase.QUEUED

        item.copy(state = state, progress = 0, attempts = attempts)
    }

    /** Restored after the process died: nothing downloads any more. */
    fun restored() = copy(items = items.map { item ->
        if (item.state == DownloadPhase.DOWNLOADING) item.copy(state = DownloadPhase.QUEUED, progress = 0) else item
    })

    fun statusOf(chapterId: Long): ChapterDownloadStatus? = items.firstOrNull { it.chapterId == chapterId }
        ?.let { ChapterDownloadStatus(it.state, it.progress) }

    /** The indicator of the chapters [onDevice] and of those of the queue, which win, of [novelId] only if given. */
    fun statuses(onDevice: Collection<Long>, novelId: Long? = null): Map<Long, ChapterDownloadStatus> =
        onDevice.associateWith { ChapterDownloadStatus.Downloaded } + items
            .filter { novelId == null || it.novelId == novelId }
            .associate { it.chapterId to ChapterDownloadStatus(it.state, it.progress) }

    private fun change(chapterId: Long, update: (ChapterDownload) -> ChapterDownload) =
        copy(items = items.map { if (it.chapterId == chapterId) update(it) else it })
}

/** The chapters of a novel queued, at the head of the queue when [first], as Mihon's « Download now ». */
internal fun DownloadQueue.enqueue(chapters: List<ChapterResponse>, novelTitle: String, first: Boolean): DownloadQueue {
    val queued = enqueue(chapters.map { it.toDownload(novelTitle) })

    return if (first) chapters.asReversed().fold(queued) { moved, chapter -> moved.moveToTop(chapter.id) } else queued
}

// The member's edits of the queue, from its screen or the novel's page; the engine's steps are members of the queue.

fun DownloadQueue.cancel(chapterIds: Collection<Long>) = copy(items = items.filterNot { it.chapterId in chapterIds })

fun DownloadQueue.clear() = copy(items = emptyList(), paused = false)

/** The chapters downloading go back to waiting: they start over on resume. */
fun DownloadQueue.pause() = copy(paused = true, items = items.map { item ->
    if (item.state == DownloadPhase.DOWNLOADING) item.copy(state = DownloadPhase.QUEUED, progress = 0) else item
})

/** The failed chapters get their attempts back. */
fun DownloadQueue.resume() = copy(paused = false, items = items.map { item ->
    if (item.state == DownloadPhase.ERROR) item.copy(state = DownloadPhase.QUEUED, attempts = 0) else item
})

fun DownloadQueue.moveToTop(chapterId: Long) = move(chapterId, toTop = true)

fun DownloadQueue.moveToBottom(chapterId: Long) = move(chapterId, toTop = false)

/** The chapters of [order] first and in that order, as a drag or a sort leaves them; the others follow. */
fun DownloadQueue.reordered(order: List<Long>): DownloadQueue {
    val byId = items.associateBy { it.chapterId }
    val placed = order.distinct().mapNotNull { byId[it] }
    val ids = placed.map { it.chapterId }.toSet()

    return copy(items = placed + items.filterNot { it.chapterId in ids })
}

/** Every chapter of the novel at the top or the bottom of the queue, in their order, as Mihon's series actions. */
fun DownloadQueue.moveSeries(novelId: Long, toTop: Boolean): DownloadQueue {
    val (series, others) = items.partition { it.novelId == novelId }

    return copy(items = if (toTop) series + others else others + series)
}

fun DownloadQueue.cancelSeries(novelId: Long) = copy(items = items.filterNot { it.novelId == novelId })

private fun DownloadQueue.move(chapterId: Long, toTop: Boolean): DownloadQueue {
    val item = items.firstOrNull { it.chapterId == chapterId } ?: return this
    val others = items - item

    return copy(items = if (toTop) listOf(item) + others else others + item)
}

/** The member's edits of the queue, from its screen, the novel's page and the notification of the downloads. */
interface DownloadQueueEdits {
    fun cancel(chapterIds: Collection<Long>)

    fun pause()

    fun reorder(order: List<Long>)

    fun moveSeries(novelId: Long, toTop: Boolean)

    fun cancelSeries(novelId: Long)

    fun clear()

    fun moveToTop(chapterId: Long)

    fun moveToBottom(chapterId: Long)
}

/** The edits made to the queue [state] holds, which starts as [initial], each a new queue. */
internal class QueueEdits(initial: DownloadQueue) : DownloadQueueEdits {
    val state = MutableStateFlow(initial)

    override fun cancel(chapterIds: Collection<Long>) = state.update { it.cancel(chapterIds) }

    override fun pause() = state.update { it.pause() }

    override fun reorder(order: List<Long>) = state.update { it.reordered(order) }

    override fun moveSeries(novelId: Long, toTop: Boolean) = state.update { it.moveSeries(novelId, toTop) }

    override fun cancelSeries(novelId: Long) = state.update { it.cancelSeries(novelId) }

    override fun clear() = state.update { it.clear() }

    override fun moveToTop(chapterId: Long) = state.update { it.moveToTop(chapterId) }

    override fun moveToBottom(chapterId: Long) = state.update { it.moveToBottom(chapterId) }
}

private const val COMPLETE = 100

private val DownloadPhase.isActive: Boolean
    get() = this == DownloadPhase.QUEUED || this == DownloadPhase.DOWNLOADING
