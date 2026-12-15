package com.novelrealm.mobile.app.offline

import android.content.Context
import androidx.core.net.toUri
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.NovelRepository
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadRequest
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.network.dataOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What the offline work needs of the container, which the application hands over as it does to the push. */
data class OfflineSources(
    val downloads: DownloadRepository,
    val settings: DownloadSettingsStore,
    val progress: ProgressRepository,
    val pending: PendingProgressStore,
    val novels: NovelRepository,
    val chapters: ChapterRepository,
)

/** The application, which holds the offline components the buttons of the download notifications reach. */
interface OfflineComponentsOwner {
    val offlineComponents: OfflineComponents
}

/**
 * The work that runs outside the screens for reading offline: the queue of downloads starts its worker whenever it has
 * something to do, the progress made without a network is sent once the network is back, and the new chapters a push
 * announces download when the settings ask for it.
 */
class OfflineComponents(context: Context, private val sources: OfflineSources, private val scope: CoroutineScope) {

    private val appContext: Context = context
    private val workerDeps by lazy {
        DownloadWorkerDeps(sources.downloads, sources.settings, DownloadNetwork(appContext,
            BuildConfig.BASE_URL.toUri().host), DownloadNotifier(appContext))
    }

    val workerFactory: WorkerFactory = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? = when (workerClassName) {
            DownloadWorker::class.java.name -> DownloadWorker(appContext, workerParameters, workerDeps)
            ProgressSyncWorker::class.java.name -> ProgressSyncWorker(appContext, workerParameters, sources.progress)
            else -> null
        }
    }

    fun start() {
        val work = sources.downloads.queue.map { it.hasWork }
        val wifiOnly = sources.settings.settings.map { it.wifiOnly }

        // Replacing the worker checks the network again with the settings, and catches a run that was ending.
        scope.launch {
            combine(work, wifiOnly, ::Pair).distinctUntilChanged().collect { (pending, _) ->
                if (pending) DownloadWorker.start(appContext, replace = true)
            }
        }

        scope.launch {
            sources.downloads.startRequests.collect {
                if (sources.downloads.queue.value.hasWork) DownloadWorker.start(appContext, replace = true)
            }
        }

        scope.launch {
            sources.pending.pending.map { it.isNotEmpty() }.distinctUntilChanged().collect { waiting ->
                if (waiting) ProgressSyncWorker.schedule(appContext)
            }
        }
    }

    /** A button of a download notification: pause, resume or cancel the whole queue. */
    fun onNotificationAction(action: String?) {
        when (action) {
            DownloadActionReceiver.ACTION_PAUSE -> sources.downloads.pause()
            DownloadActionReceiver.ACTION_RESUME -> sources.downloads.resume()
            DownloadActionReceiver.ACTION_CLEAR -> sources.downloads.clear()
        }
    }

    /** The [count] newest chapters of a novel a push announced, when the settings download new chapters. */
    fun downloadNewChapters(novelId: Long, count: Int) {
        if (!sources.settings.settings.value.downloadNewChapters) return

        enqueue(novelId) { it.takeLast(count.coerceAtLeast(1)) }
    }

    /**
     * The chapters [chapterIds] of a novel: those the Download button of a notification [asked] for, or those an
     * update of the library found, when the settings download new chapters.
     */
    fun downloadChapters(novelId: Long, chapterIds: List<Long>, asked: Boolean) {
        val wanted = chapterIds.toSet()

        if (asked || sources.settings.settings.value.downloadNewChapters) {
            enqueue(novelId) { chapters -> chapters.filter { it.id in wanted } }
        }
    }

    private fun enqueue(novelId: Long, pick: (List<ChapterResponse>) -> List<ChapterResponse>) {
        scope.launch {
            val novel = sources.novels.getNovelDetail(novelId).dataOrNull() ?: return@launch
            val chapters = sources.chapters.getChapters(novelId).dataOrNull() ?: return@launch

            sources.downloads.enqueue(DownloadRequest(novel, pick(chapters)))
        }
    }
}
