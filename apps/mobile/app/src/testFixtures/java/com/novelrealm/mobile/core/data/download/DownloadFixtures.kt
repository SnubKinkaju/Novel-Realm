package com.novelrealm.mobile.core.data.download

import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.offline.ChapterFiles
import com.novelrealm.mobile.core.data.offline.DownloadIndex
import com.novelrealm.mobile.core.data.offline.DownloadedShelf
import com.novelrealm.mobile.core.data.offline.scan
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.Json

/**
 * The downloads of an account that downloaded nothing, kept under [folder]: a screen reads them and finds no chapter.
 * Its queue never runs, so it reads no text from anywhere.
 */
fun noDownloads(folder: File, dispatcher: CoroutineDispatcher, scope: CoroutineScope): DownloadRepository {
    val json = Json { ignoreUnknownKeys = true }
    val files = ChapterFiles(folder.resolve("chapters"), json)
    val fetcher = ChapterFetcher(ChapterTextSource { _, _ -> ApiResult.Error(null, "No text in a screen test") })

    return DownloadRepository(DownloadedShelf(files, DownloadIndex(files::scan), dispatcher), fetcher,
        DownloadQueueStore(folder.resolve("queue.journal"), null), DownloadSettingsStore(InMemorySharedPreferences()),
        scope)
}
