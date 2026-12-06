// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.data.download

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.StorageSpace
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isConnectionFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

private const val RETRY_DELAY_MILLIS = 2_000L
private const val POLL_MILLIS = 250L

/** How a run of the queue ended: emptied, paused by the user, or stopped to wait for the network it needs. */
enum class DownloadRun { DONE, PAUSED, WAITING }

/** The novel the chapters belong to, as the queue and the novel page of the device need it. */
data class DownloadRequest(val novel: NovelDetailResponse, val chapters: List<ChapterResponse>)

/**
 * The downloads of chapters, as Mihon's DownloadManager: the queue, which a worker runs with [run], and the chapters
 * on the device. A chapter is downloaded once: one on the device or in the queue is not queued again.
 */
class DownloadRepository private constructor(
    private val shelf: DownloadedShelf,
    private val fetcher: ChapterFetcher,
    private val store: DownloadQueueStore,
    private val settings: DownloadSettingsStore,
    private val scope: CoroutineScope,
    edits: QueueEdits,
) : DownloadQueueEdits by edits {
    constructor(
        shelf: DownloadedShelf,
        fetcher: ChapterFetcher,
        store: DownloadQueueStore,
        settings: DownloadSettingsStore,
        scope: CoroutineScope,
    ) : this(shelf, fetcher, store, settings, scope, QueueEdits(store.read()))

    private val state = edits.state
    private val waitState = MutableStateFlow<DownloadWait?>(null)
    private val runningState = MutableStateFlow(false)
    private val starts = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val queue: StateFlow<DownloadQueue> = state.asStateFlow()

    /** Why the queue waits instead of downloading; null while nothing holds it back. */
    val waiting: StateFlow<DownloadWait?> = waitState.asStateFlow()

    /** Whether a run downloads the queue now, as Mihon's isDownloaderRunning. */
    val running: StateFlow<Boolean> = runningState.asStateFlow()

    /** The asks to run the queue at once, whatever held it back: the worker that runs it listens. */
    val startRequests: Flow<Unit> = starts

    /** The ids of the downloaded chapters, by novel. */
    val downloaded: StateFlow<Map<Long, Set<Long>>> = shelf.downloaded

    init {
        scope.launch { shelf.load() }
        // One writer, always with the latest queue: the store writes only what changed since its last write.
        scope.launch { state.collect(store::write) }
    }

    /** The indicator of each chapter of a novel that is downloaded or in the queue; the others are absent. */
    fun statuses(novelId: Long): Flow<Map<Long, ChapterDownloadStatus>> = combine(state, downloaded) { queue, index ->
        val onDevice = index[novelId].orEmpty().associateWith { ChapterDownloadStatus.Downloaded }
        val queued = queue.items.filter { it.novelId == novelId }
            .associate { it.chapterId to ChapterDownloadStatus(it.state, it.progress) }

        onDevice + queued
    }

    /** The indicator of every chapter downloaded or in the queue, whatever its novel; the others are absent. */
    val allStatuses: Flow<Map<Long, ChapterDownloadStatus>> = combine(state, downloaded) { queue, index ->
        val onDevice = index.values.flatten().associateWith { ChapterDownloadStatus.Downloaded }

        onDevice + queue.items.associate { it.chapterId to ChapterDownloadStatus(it.state, it.progress) }
    }

    /**
     * Queues the chapters not on the device yet, at the head of the queue when [first], as Mihon's « Download now ».
     * The work outlives the screen that asked for it.
     */
    fun enqueue(request: DownloadRequest, first: Boolean = false): Job = scope.launch {
        val onDevice = downloaded.value[request.novel.id].orEmpty()
        val wanted = request.chapters.filterNot { it.id in onDevice }

        if (wanted.isEmpty()) return@launch

        shelf.saveNovel(request.novel)
        state.update { queue ->
            val queued = queue.enqueue(wanted.map { it.toDownload(request.novel.title) })

            if (first) wanted.asReversed().fold(queued) { moved, chapter -> moved.moveToTop(chapter.id) } else queued
        }
    }

    /** Resumes a paused queue, and tries again at once a queue that waited for the network. */
    fun resume() {
        state.update { it.resume() }
        starts.tryEmit(Unit)
    }

    /** What keeps the queue from running, as the worker found it before a run; null lets it run. */
    fun hold(reason: DownloadWait?) {
        waitState.value = reason
    }

    fun delete(novelId: Long, chapterIds: Collection<Long>): Job {
        cancel(chapterIds)

        return scope.launch { shelf.delete(novelId, chapterIds) }
    }

    fun deleteAll(): Job {
        clear()

        return scope.launch { shelf.deleteAll() }
    }

    suspend fun space(): StorageSpace = shelf.space()

    /** The chapters read lose their download when the settings ask for it; the work outlives the screen. */
    fun onChaptersRead(chapterIds: List<Long>) {
        if (!settings.settings.value.deleteAfterRead) return

        scope.launch {
            shelf.load()
            chapterIds.groupBy { shelf.novelOf(it) }.forEach { (novelId, ids) ->
                if (novelId != null) shelf.delete(novelId, ids)
            }
        }
    }

    /**
     * Downloads the queue, [PARALLEL_DOWNLOADS] chapters at a time, until nothing waits, the queue pauses, or the
     * network it needs goes, which [issue] tells between two chapters: the chapters it was downloading then wait
     * again, for the next run, and [waiting] says why. One run goes at a time, so a chapter still marked as
     * downloading when it starts belongs to a run that was stopped.
     */
    suspend fun run(issue: () -> DownloadWait?): DownloadRun = supervisorScope {
        shelf.load()
        state.update { it.restored() }
        waitState.value = null
        runningState.value = true

        val engine = QueueRun(this)
        val watcher = launch { state.collect { engine.stopRemoved() } }

        try {
            while (engine.keepsGoing(issue) && (engine.startNext() || engine.busy)) delay(POLL_MILLIS)
        } finally {
            watcher.cancel()
            withContext(NonCancellable) { shelf.flushAll() }
            runningState.value = false
        }

        engine.end()
    }

    /** One run of the queue: the jobs it started, by chapter, and whether the network failed it. */
    private inner class QueueRun(private val runScope: CoroutineScope) {
        private val jobs = ConcurrentHashMap<Long, Job>()

        @Volatile var offline = false

        /** False once the network the queue needs is gone: what downloads stops and waits again. */
        fun keepsGoing(issue: () -> DownloadWait?): Boolean {
            val reason = issue() ?: DownloadWait.NO_NETWORK.takeIf { offline } ?: return true

            waitState.value = reason
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            state.update { it.restored() }

            return false
        }

        fun end(): DownloadRun = when {
            waitState.value != null -> DownloadRun.WAITING
            state.value.paused -> DownloadRun.PAUSED
            else -> DownloadRun.DONE
        }

        /** A job leaves the map only once the queue holds its result, so the run never ends before. */
        val busy: Boolean get() = jobs.isNotEmpty()

        /** True when it started a chapter. */
        fun startNext(): Boolean {
            val next = state.value.nextToStart().filterNot { jobs.containsKey(it.chapterId) }

            next.forEach { item ->
                state.update { it.started(item.chapterId) }

                val job = runScope.launch(start = CoroutineStart.LAZY) { download(item) }

                jobs[item.chapterId] = job
                job.start()
            }

            return next.isNotEmpty()
        }

        /**
         * A chapter cancelled, or sent back to waiting by a pause, stops downloading. The jobs are copied before the
         * queue is read, and the queue as it is now rather than as the change that called: a job is put after its
         * chapter is marked as downloading, so a job just started is never taken for a removed one, which would leave
         * its chapter downloading for ever. The copy goes through the array of the map, which other threads change.
         */
        fun stopRemoved() {
            val started = ArrayList(jobs.keys)
            val downloading = state.value.running.mapTo(HashSet()) { it.chapterId }

            started.filterNot { it in downloading }.forEach { id -> jobs.remove(id)?.cancel() }
        }

        /** The job leaves the map in any case, a crash included, so that the run never waits for it forever. */
        private suspend fun download(item: ChapterDownload) {
            try {
                finish(item, fetcher.fetch(item.chapterId) { percent ->
                    state.update { it.progressed(item.chapterId, percent) }
                })
            } finally {
                jobs.remove(item.chapterId)
            }
        }

        private suspend fun finish(item: ChapterDownload, result: ApiResult<ChapterDetailResponse>) {
            val id = item.chapterId
            val saved = result is ApiResult.Success && try {
                shelf.save(result.data)
                true
            } catch (_: IOException) {
                false
            }

            if (saved) {
                val queue = state.updateAndGet { it.completed(id) }

                if (!queue.hasActive(item.novelId)) shelf.flush(item.novelId)

                return
            }

            val connection = (result as? ApiResult.Error)?.isConnectionFailure == true

            if (connection) offline = true else delay(RETRY_DELAY_MILLIS * (item.attempts + 1))
            state.update { it.failed(id, counted = !connection) }
        }
    }
}

private fun ChapterResponse.toDownload(novelTitle: String) = ChapterDownload(
    novelId = novelId,
    novelTitle = novelTitle,
    chapterId = id,
    chapterNumber = chapterNumber,
    chapterTitle = title,
    publishedAt = createdAt,
)
