// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the storage part of app/src/main/java/eu/kanade/presentation/more/settings/
// screen/SettingsDataScreen.kt (getStorageInfo, the chapter cache's size and its clearing, the clearing at launch) and
// clearChapterCache of app/src/main/java/eu/kanade/tachiyomi/data/cache/ChapterCache.kt.
// Modified for Novel Realm: the downloads sit in the app's own folder, so the gauge is of that folder alone; deleting
// every download, which Mihon leaves to the file manager, is offered here.
package com.novelrealm.mobile.core.data.download.storage

import com.novelrealm.mobile.core.data.download.files.DownloadSpaceCheck
import com.novelrealm.mobile.core.data.download.files.StorageSpace
import com.novelrealm.mobile.core.data.download.manager.DownloadManager
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** What the storage settings show: the downloads and the storage they sit on, and the reader's text cache. */
data class StorageUsage(val downloads: StorageSpace, val downloadCount: Int, val chapterCacheBytes: Long)

/** Measures and clears what the app stores of the chapters. */
class StorageRepository(
    private val downloadManager: DownloadManager,
    private val space: DownloadSpaceCheck,
    private val chapterCache: File,
    private val io: CoroutineContext,
) {

    /** Signals each change of the downloads, a scan of their folder among them, after which [usage] counts anew. */
    val changes: Flow<Unit> get() = downloadManager.cacheChanges

    suspend fun usage(): StorageUsage = withContext(io) {
        val downloads = space.measure(downloadManager.targets.provider.root)
        val count = downloadManager.targets.cache.getTotalDownloadCount()

        StorageUsage(downloads, count, chapterCache.sizeOnDisk())
    }

    /** Deletes every download of every profile, after emptying the queue that would write more. */
    suspend fun deleteAllDownloads() {
        downloadManager.clearQueue()

        val root = downloadManager.targets.provider.root

        withContext(io) { root.listFiles().orEmpty().forEach { it.deleteRecursively() } }
        downloadManager.targets.cache.invalidateCache()
    }

    /** Deletes the texts the reader keeps for a while; returns how many it deleted. */
    suspend fun clearChapterCache(): Int = withContext(io) {
        chapterCache.walkBottomUp().filter(File::isFile).count { it.delete() }
    }
}

private fun File.sizeOnDisk(): Long = walkBottomUp().filter(File::isFile).sumOf(File::length)
