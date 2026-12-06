package com.novelrealm.mobile.di

import android.content.Context
import com.novelrealm.client.api.ChapterProgressApi
import com.novelrealm.client.api.NovelReadingApi
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.data.download.ChapterFetcher
import com.novelrealm.mobile.core.data.download.DownloadQueueStore
import com.novelrealm.mobile.core.data.download.DownloadRepository
import com.novelrealm.mobile.core.data.download.DownloadSettingsStore
import com.novelrealm.mobile.core.data.history.HistoryChanges
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.PendingProgressStore
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.core.data.reading.NovelReadingRepository
import com.novelrealm.mobile.core.data.reading.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * What the app keeps for reading without a network: the downloaded chapters, their queue and settings, and the reading
 * progress waiting for the server. The catalog and the progress repositories of the container read through it.
 */
internal class OfflineGraph(context: Context, private val network: AppNetwork, private val scope: CoroutineScope) {

    private val appContext: Context = context.applicationContext

    private val files by lazy { ChapterFiles(ChapterFiles.rootFolder(appContext), network.json) }

    val shelf: DownloadedShelf by lazy { DownloadedShelf(files, DownloadIndex(files::scan), Dispatchers.IO) }

    val settingsStore: DownloadSettingsStore by lazy { DownloadSettingsStore(appContext) }

    val pendingProgressStore: PendingProgressStore by lazy { PendingProgressStore(appContext) }

    // The client of the API without its logging, which would read a chapter whole before the queue could count it.
    val downloadRepository: DownloadRepository by lazy {
        val fetcher = ChapterFetcher(network.liveClient, BuildConfig.BASE_URL.toHttpUrl(), network.json, Dispatchers.IO)

        DownloadRepository(shelf, fetcher, DownloadQueueStore(appContext), settingsStore, scope)
    }

    /** The readings the reader records and the marks of read the user makes, for the history to know it is old. */
    val historyChanges = HistoryChanges()

    /** The marks of read the user makes delete the downloads, as the settings ask. */
    fun readingRepository(api: NovelReadingApi) =
        NovelReadingRepository(api, downloadRepository::onChaptersRead, historyChanges)

    /** The progress the reader cannot send waits on the device; a chapter it finishes may lose its download. */
    fun progressRepository(api: ChapterProgressApi) =
        ProgressRepository(api, pendingProgressStore, downloadRepository::onChaptersRead, historyChanges)
}
