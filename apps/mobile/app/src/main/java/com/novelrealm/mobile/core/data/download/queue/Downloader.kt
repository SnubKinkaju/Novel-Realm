// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/Downloader.kt.
// Modified for Novel Realm: split in four, this class keeping the lifecycle (start, stop, pause, the edits of the
// queue under its lock) while DownloadQueue holds the queue, DownloadQueueRunner the run and ChapterDownloadWriter
// the chapter; a pause is a stop that keeps the queue; the queue of each profile is restored
// when the profile opens; the warnings are values the notifier words.
package com.novelrealm.mobile.core.data.download.queue

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The parts of the downloader: its queue, its store, the run that downloads it and what it tells the member. */
class DownloaderParts(
    val queue: DownloadQueue,
    val store: DownloadStore,
    val runner: DownloadQueueRunner,
    val notifier: DownloadNotifierBridge,
)

/** Downloads the chapters of its queue, which [queueState] shows; the download worker starts and stops it. */
class Downloader(private val parts: DownloaderParts, private val resolver: DownloadResolver) {

    // Held by every start, stop and edit of the queue, which come from the screens, the worker and the deletions, so a
    // check of isRunning cannot interleave with another caller's start or stop
    private val lock = Mutex()

    private val queue get() = parts.queue

    @Volatile
    var isPaused: Boolean = false
        private set

    val queueState: StateFlow<List<Download>> get() = queue.queueState

    val isRunning: Boolean get() = parts.runner.isRunning

    /** Starts the downloader; returns false when it runs already or has nothing to download. */
    suspend fun start(): Boolean = lock.withLock { startLocked() }

    /**
     * Stops the downloader, telling the member why with [warning]; a [pause] keeps the queue for a later start, and
     * leaves the chapter that was downloading in line rather than in error.
     */
    suspend fun stop(warning: DownloadWarning? = null, pause: Boolean = false) = lock.withLock {
        stopLocked(warning, pause)
    }

    /** Stops the run [owner] when it broke, or when nothing is left to download; a newer run is left alone. */
    suspend fun stopIf(owner: Job, broken: Boolean) = lock.withLock {
        val current = parts.runner.isRunning && owner.isActive
        val finished = queueState.value.none { it.status <= Download.State.DOWNLOADING }

        if (current && (broken || finished)) stopLocked(null, pause = false)
    }

    /** Adds [downloads] to the queue; returns true when the downloader should start because the queue was empty. */
    suspend fun queueChapters(downloads: List<Download>): Boolean {
        val wasEmpty = queueState.value.isEmpty()
        val added = queue.addAll(downloads)

        if (added.isNotEmpty() && wasEmpty && isLarge(queueState.value)) {
            parts.notifier.onWarning(DownloadWarning.LARGE_QUEUE)
        }

        return added.isNotEmpty() && wasEmpty
    }

    /** Replaces the queue with what [transform] makes of it, under the lock, pausing a run meanwhile. */
    suspend fun updateQueue(transform: (List<Download>) -> List<Download>) = editQueue { queue.update(transform) }

    /** Removes the chapters [chapterIds] from the queue, keeping the state of the downloads that stay. */
    suspend fun dequeue(chapterIds: Set<Long>) = editQueue { queue.removeIf { it.chapter.id in chapterIds } }

    /** Shows the queue of the profile just opened, which its store holds; the queue of the last one stops. */
    suspend fun restore() = lock.withLock {
        parts.runner.cancel()
        isPaused = false
        queue.load(resolver.resolve(parts.store.restore()))
        parts.notifier.dismissProgress()
    }

    private fun startLocked(): Boolean {
        if (isRunning || queueState.value.isEmpty()) return false

        val pending = queueState.value.filter { it.status != Download.State.DOWNLOADED }

        pending.forEach { if (it.status != Download.State.QUEUE) it.status = Download.State.QUEUE }
        isPaused = false
        parts.runner.launch { owner, broken -> stopIf(owner, broken) }

        return pending.isNotEmpty()
    }

    private fun stopLocked(warning: DownloadWarning?, pause: Boolean) {
        parts.runner.cancel()
        queue.interrupt(if (pause) Download.State.QUEUE else Download.State.ERROR)
        isPaused = isPaused || pause

        when {
            warning != null -> parts.notifier.onWarning(warning)
            isPaused && queueState.value.isNotEmpty() -> parts.notifier.onPaused()
            else -> parts.notifier.onComplete()
        }

        if (warning == null) isPaused = false
    }

    private suspend inline fun editQueue(edit: () -> Unit) = lock.withLock {
        val wasRunning = isRunning

        if (wasRunning) {
            parts.runner.cancel()
            queue.interrupt(Download.State.QUEUE)
        }

        edit()

        if (wasRunning && queueState.value.isEmpty()) {
            stopLocked(null, pause = false)
        } else if (wasRunning) {
            startLocked()
        }
    }

    companion object {
        /** The most chapters of one source Mihon queues without a warning; a library update offers no more at once. */
        const val CHAPTERS_PER_SOURCE_QUEUE_WARNING_THRESHOLD = 15
        const val DOWNLOADS_QUEUED_WARNING_THRESHOLD = 30
    }
}

private fun isLarge(queue: List<Download>): Boolean {
    val bySource = queue.groupBy { it.source.id }.maxOfOrNull { it.value.size } ?: 0

    return queue.size > Downloader.DOWNLOADS_QUEUED_WARNING_THRESHOLD ||
        bySource > Downloader.CHAPTERS_PER_SOURCE_QUEUE_WARNING_THRESHOLD
}
