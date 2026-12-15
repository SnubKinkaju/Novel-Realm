package com.novelrealm.mobile.app.libraryupdate

import android.content.Context
import androidx.core.net.toUri
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.app.offline.DownloadNetwork
import com.novelrealm.mobile.core.data.library.refresh.LibraryRefreshRepository
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateRequestStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * What the update of the library needs of the container: [markRead] marks chapters read, and [download] downloads
 * chapters, always when a notification asks, else when the settings download new chapters.
 */
class LibraryUpdateSources(
    val refresh: LibraryRefreshRepository,
    val requests: LibraryUpdateRequestStore,
    val settings: LibraryUpdateSettingsStore,
    val download: (novelId: Long, chapterIds: List<Long>, asked: Boolean) -> Unit,
    val markRead: suspend (novelId: Long, chapterIds: List<Long>) -> Unit,
)

/** The application, which holds the components the buttons of the notifications of the update reach. */
interface LibraryUpdateComponentsOwner {
    val libraryUpdateComponents: LibraryUpdateComponents
}

/**
 * The update of the library outside the screens: scheduled while the settings turn it on and cancelled once they turn
 * it off, started at once when a screen asks for it, and answering the buttons of its notifications.
 */
class LibraryUpdateComponents(
    context: Context,
    private val sources: LibraryUpdateSources,
    private val scope: CoroutineScope,
) {
    private val appContext: Context = context
    private val notifier by lazy { LibraryUpdateNotifier(appContext) }

    // WorkManager builds its workers with the factory below: it is reached only once it is initialized.
    private val scheduler by lazy {
        LibraryUpdateScheduler(WorkManager.getInstance(appContext),
            DownloadNetwork(appContext, BuildConfig.BASE_URL.toUri().host))
    }

    private val workerDeps by lazy {
        LibraryUpdateWorkerDeps(sources.refresh, sources.requests, sources.settings, notifier, scheduler) { novels ->
            novels.forEach { novel -> sources.download(novel.novelId, novel.chapters.map { it.id }, false) }
        }
    }

    val workerFactory: WorkerFactory = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? = when (workerClassName) {
            LibraryUpdateWorker::class.java.name -> LibraryUpdateWorker(appContext, workerParameters, workerDeps)
            else -> null
        }
    }

    fun start() {
        val settings = sources.settings.settings

        scope.launch {
            settings.map { it.intervalHours to it.deviceRestrictions }.distinctUntilChanged().collect {
                scheduler.schedule(settings.value)
            }
        }

        // A request the worker cannot take, another update running, is dropped as Mihon's startNow drops it.
        scope.launch {
            sources.requests.state.map { it.pending }.distinctUntilChanged().filterNotNull().collect { asked ->
                if (!scheduler.startNow(asked)) sources.requests.finished()
            }
        }
    }

    /** A button of a notification of the update; Mark as read and Download dismiss the notification of the novel. */
    fun onAction(action: LibraryUpdateAction) {
        scope.launch {
            when (action) {
                LibraryUpdateAction.Cancel -> scheduler.stop(sources.settings.settings.value)
                is LibraryUpdateAction.MarkRead -> {
                    sources.markRead(action.novelId, action.chapterIds)
                    notifier.dismiss(action.novelId)
                }
                is LibraryUpdateAction.Download -> {
                    sources.download(action.novelId, action.chapterIds, true)
                    notifier.dismiss(action.novelId)
                }
            }
        }
    }
}
