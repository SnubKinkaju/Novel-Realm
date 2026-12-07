package com.novelrealm.mobile.core.data.download

import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * The downloads of an account that downloaded nothing, kept under [folder]: a screen reads them and finds no chapter.
 * Its queue never runs, so its client reaches no server.
 */
fun noDownloads(folder: File, dispatcher: CoroutineDispatcher, scope: CoroutineScope): DownloadRepository {
    val json = Json { ignoreUnknownKeys = true }
    val files = ChapterFiles(folder.resolve("chapters"), json)
    val fetcher = ChapterFetcher(OkHttpClient(), "http://localhost/".toHttpUrl(), json, dispatcher)

    return DownloadRepository(DownloadedShelf(files, DownloadIndex(files::scan), dispatcher), fetcher,
        DownloadQueueStore(folder.resolve("queue.journal"), null), DownloadSettingsStore(InMemorySharedPreferences()),
        scope)
}
