// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/download/DownloadCache.kt.
// Modified for Novel Realm: manga renamed novel; the folders are found by the natural keys of DownloadProvider, so a
// lookup hashes an address instead of building a valid file name; the scan and the disk index live in
// DownloadCacheIndex.kt; the index is replaced whole under the lock, so the lookups never take it; a row that knows
// only its source and its address, as one of Updates, is found among the chapters of its source.
package com.novelrealm.mobile.core.data.download.files

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How the cache reads the disk: the folder scan, the index kept between starts and the clock of its renewal. */
class DownloadCacheDisk(
    val scan: () -> RootDirectory,
    val index: DownloadDiskIndex,
    val now: () -> Long = System::currentTimeMillis,
)

/**
 * The downloads folder as it was last scanned, so that "is it downloaded" never reads the disk: a row of a list asks
 * here. The scan is renewed after [RENEW_INTERVAL], since the member may delete files behind the app's back; the
 * lookups answer from the last scan meanwhile, and [changes] tells the screens when it changed.
 */
class DownloadCache(
    private val scope: CoroutineScope,
    private val disk: DownloadCacheDisk,
    private val io: CoroutineContext,
) {
    private val changeSignals = Channel<Unit>(Channel.UNLIMITED)
    private val mutex = Mutex()
    private val initJob: Job

    @Volatile
    private var index = IndexedRoot(RootDirectory())

    @Volatile
    private var lastRenew = 0L
    private var renewalJob: Job? = null
    private var diskWriteJob: Job? = null

    val changes: Flow<Unit> = changeSignals.receiveAsFlow()
        .onStart { emit(Unit) }
        .shareIn(scope, SharingStarted.Lazily, 1)

    init {
        initJob = scope.launch(io) {
            mutex.withLock {
                disk.index.read()?.let {
                    index = IndexedRoot(it)
                    lastRenew = disk.now()
                }
            }
        }
    }

    /** The ids of the downloaded chapters among [chapters], all of [novel]. */
    fun getDownloadedChapterIds(chapters: List<Chapter>, novel: Novel): Set<Long> {
        renewCache()

        val files = index.novelDir(novel)?.chapterFiles.orEmpty()

        if (files.isEmpty()) return emptySet()

        return chapters.filter { DownloadProvider.getChapterFileName(it.url) in files }.mapTo(HashSet()) { it.id }
    }

    fun isChapterDownloaded(chapterUrl: String, novel: Novel): Boolean {
        renewCache()

        return index.novelDir(novel)?.chapterFiles?.contains(DownloadProvider.getChapterFileName(chapterUrl)) == true
    }

    /**
     * Whether the chapter at [chapterUrl] of a novel of [sourceId] is downloaded, for a row that knows no more of its
     * novel: a chapter's address names one chapter of its site, whichever novel holds it.
     */
    fun isChapterDownloaded(sourceId: Long, chapterUrl: String): Boolean {
        renewCache()

        return DownloadProvider.getChapterFileName(chapterUrl) in index.chapterFilesOf(sourceId)
    }

    /** The number of downloaded chapters of each of [novels], by novel id. */
    fun getDownloadCounts(novels: List<Novel>): Map<Long, Int> {
        renewCache()

        return novels.associate { it.id to (index.novelDir(it)?.chapterFiles?.size ?: 0) }
    }

    fun getTotalDownloadCount(): Int {
        renewCache()

        return index.root.sourceDirs.values.sumOf { source -> source.novelDirs.values.sumOf { it.chapterFiles.size } }
    }

    /** Records [chapterFile], just written in the folder of its novel. */
    suspend fun addChapter(chapterFile: File) {
        val novelDir = chapterFile.parentFile ?: return
        val sourceKey = novelDir.parentFile?.name ?: return

        edit { root -> root.withChapters(sourceKey, novelDir.name) { it + chapterFile.name } }
    }

    /** Forgets the chapters at [chapterUrls] of the novel at [novelUrl] on [sourceId]. */
    suspend fun removeChapters(sourceId: Long, novelUrl: String, chapterUrls: Collection<String>) {
        val names = chapterUrls.mapTo(HashSet(), DownloadProvider::getChapterFileName)
        val sourceKey = index.keyOf(sourceId) ?: return

        edit { root -> root.withChapters(sourceKey, DownloadProvider.getNovelDirName(novelUrl)) { it - names } }
    }

    suspend fun removeNovel(sourceId: Long, novelUrl: String) {
        val sourceKey = index.keyOf(sourceId) ?: return

        edit { root -> root.withoutNovel(sourceKey, DownloadProvider.getNovelDirName(novelUrl)) }
    }

    /** Scans the folders again now, as after the member cleared them from the settings. */
    fun invalidateCache() {
        lastRenew = 0L
        renewalJob?.cancel()
        renewCache(deleteDiskIndex = true)
    }

    private fun renewCache(deleteDiskIndex: Boolean = false) {
        if (lastRenew + RENEW_INTERVAL >= disk.now() || renewalJob?.isActive == true) return

        renewalJob = scope.launch(io) {
            initJob.join()

            // The index on disk, read meanwhile, stands for a scan until it is as old as one
            val fresh = lastRenew + RENEW_INTERVAL >= disk.now()

            if (deleteDiskIndex) disk.index.delete()

            if (deleteDiskIndex || !fresh) {
                val scanned = disk.scan()

                edit { scanned }
                lastRenew = disk.now()
            }
        }
    }

    private suspend fun edit(change: (RootDirectory) -> RootDirectory) {
        mutex.withLock { index = IndexedRoot(change(index.root)) }
        changeSignals.trySend(Unit)
        diskWriteJob?.cancel()
        diskWriteJob = scope.launch(io) {
            delay(DISK_WRITE_DELAY)
            disk.index.write(index.root)
        }
    }

    private companion object {
        val RENEW_INTERVAL = 1.hours.inWholeMilliseconds
        val DISK_WRITE_DELAY = 1.seconds
    }
}

/** The scanned [root], with the id of the source each folder belongs to, derived from its key as the sources do. */
private class IndexedRoot(val root: RootDirectory) {
    private val keysById: Map<Long, String> = root.sourceDirs.keys.associateBy(HttpSource::generateId)

    // Built once per scan or change, the first time a row asks a source for a chapter without its novel
    private val chapterFilesBySource = HashMap<String, Set<String>>()

    fun keyOf(sourceId: Long): String? = keysById[sourceId]

    fun chapterFilesOf(sourceId: Long): Set<String> {
        val key = keyOf(sourceId) ?: return emptySet()

        return synchronized(chapterFilesBySource) {
            chapterFilesBySource.getOrPut(key) {
                root.sourceDirs[key]?.novelDirs?.values.orEmpty().flatMapTo(HashSet()) { it.chapterFiles }
            }
        }
    }

    fun novelDir(novel: Novel): NovelDirectory? {
        val novelDirs = keyOf(novel.source)?.let(root.sourceDirs::get)?.novelDirs

        // Hashing the address is the costly part of a lookup, skipped for a source without downloads
        return if (novelDirs.isNullOrEmpty()) null else novelDirs[DownloadProvider.getNovelDirName(novel.url)]
    }
}

private fun RootDirectory.withChapters(
    sourceKey: String,
    novelDirName: String,
    change: (Set<String>) -> Set<String>,
): RootDirectory {
    val source = sourceDirs[sourceKey] ?: SourceDirectory()
    val chapters = change(source.novelDirs[novelDirName]?.chapterFiles.orEmpty())

    val novels = source.novelDirs + (novelDirName to NovelDirectory(chapters))

    return RootDirectory(sourceDirs + (sourceKey to SourceDirectory(novels)))
}

private fun RootDirectory.withoutNovel(sourceKey: String, novelDirName: String): RootDirectory {
    val novels = sourceDirs[sourceKey]?.novelDirs.orEmpty() - novelDirName

    val sources = if (novels.isEmpty()) sourceDirs - sourceKey else sourceDirs + (sourceKey to SourceDirectory(novels))

    return RootDirectory(sources)
}
