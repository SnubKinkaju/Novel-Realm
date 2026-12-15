package com.novelrealm.mobile.di

import android.content.Context
import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.api.NovelReadingApi
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.download.ChapterFetcher
import com.novelrealm.mobile.core.data.download.DownloadQueueStore
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.data.offline.AccountFolders
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.allocatableBytes
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.textposition.TextPositionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * What the app keeps for reading without a network: the downloaded chapters, their queue and settings, and the reading
 * progress waiting for the server. The catalog and the progress repositories of the container read through it. The
 * queue reads the chapters where the reader reads them, [texts], which the container builds once it is asked for.
 */
internal class OfflineGraph(
    context: Context,
    private val network: AppNetwork,
    private val scope: CoroutineScope,
    private val session: SessionStore,
    private val texts: () -> ChapterTextSource,
) {

    private val appContext: Context = context.applicationContext

    private val folders by lazy { AccountFolders(appContext.filesDir) }

    private val files by lazy {
        ChapterFiles(folders.chapters(null), network.json) { file -> allocatableBytes(appContext, file) }
    }

    private val downloadedShelf by lazy { DownloadedShelf(files, DownloadIndex(files::scan), Dispatchers.IO, folders) }

    /** The downloads of the account signed in, which the downloads switch: reading it builds them. */
    val shelf: DownloadedShelf get() = downloadRepository.let { downloadedShelf }

    val settingsStore: DownloadSettingsStore by lazy { DownloadSettingsStore(appContext) }

    val pendingProgressStore: PendingProgressStore by lazy { PendingProgressStore(appContext).also(session::register) }

    val downloadRepository: DownloadRepository by lazy {
        val fetcher = ChapterFetcher { chapterId, chapter -> texts().text(chapterId, chapter) }
        val queue = DownloadQueueStore(appContext, folders::queue)

        DownloadRepository(downloadedShelf, fetcher, queue, settingsStore, scope).also { session.register(it.session) }
    }

    /** The readings the reader records and the marks of read the user makes, for the history to know it is old. */
    val historyChanges = HistoryChanges()

    /** The marks of read the user makes delete the downloads, as the settings ask. */
    fun readingRepository(api: NovelReadingApi) =
        NovelReadingRepository(api, downloadRepository::onChaptersRead, historyChanges)

    /** The progress the reader cannot send waits on the device; a chapter it finishes may lose its download. */
    fun progressRepository(api: ChapterProgressApi) =
        ProgressRepository(api, pendingProgressStore, downloadRepository::onChaptersRead, historyChanges,
            TextPositionStore(appContext))
}
