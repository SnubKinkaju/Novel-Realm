package com.novelrealm.mobile.core.data.offline

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** What the device keeps of the downloaded novels, which the catalog reads before or instead of the network. */
interface OfflineShelf {

    suspend fun chapter(chapterId: Long): ChapterDetailResponse?

    /** The downloaded chapters of a novel; empty when none is. */
    suspend fun chapters(novelId: Long): List<ChapterResponse>

    suspend fun novel(novelId: Long): NovelDetailResponse?

    /** A device with nothing downloaded, for the repositories built without downloads. */
    object Empty : OfflineShelf {
        override suspend fun chapter(chapterId: Long): ChapterDetailResponse? = null

        override suspend fun chapters(novelId: Long): List<ChapterResponse> = emptyList()

        override suspend fun novel(novelId: Long): NovelDetailResponse? = null
    }
}

/**
 * The downloads on the device: the index answers what is there at once, the files hold the text, and each novel has
 * one writer at a time. Reads and writes run on the IO dispatcher; [load] reads the folders into the index once.
 */
class DownloadedShelf private constructor(
    private val files: ChapterFiles,
    private val index: DownloadIndex,
    private val ioDispatcher: CoroutineDispatcher,
    private val novels: DownloadedNovels,
) : OfflineShelf by DownloadedReads(files, index, novels, ioDispatcher) {

    constructor(files: ChapterFiles, index: DownloadIndex, ioDispatcher: CoroutineDispatcher) :
        this(files, index, ioDispatcher, DownloadedNovels(files))

    /** The ids of the downloaded chapters, by novel. */
    val downloaded: StateFlow<Map<Long, Set<Long>>> = index.chapters

    suspend fun load() = withContext(ioDispatcher) { index.load() }

    fun novelOf(chapterId: Long): Long? = index.novelOf(chapterId)

    suspend fun saveNovel(novel: NovelDetailResponse) = withContext(ioDispatcher) { novels.saveNovel(novel) }

    /** Its list reaches the disk with the next [flush] of its novel. */
    suspend fun save(chapter: ChapterDetailResponse) = withContext(ioDispatcher) {
        novels.saveChapter(chapter)
        index.added(chapter.novelId, chapter.id)
    }

    /** Writes the list of the chapters of the novel, once a batch of its downloads ends. */
    suspend fun flush(novelId: Long) = withContext(ioDispatcher) { novels.flush(novelId) }

    suspend fun flushAll() = withContext(ioDispatcher) { novels.flushAll() }

    suspend fun delete(novelId: Long, chapterIds: Collection<Long>) = withContext(ioDispatcher) {
        novels.delete(novelId, chapterIds)
        index.removed(novelId, chapterIds)
    }

    suspend fun deleteAll() = withContext(ioDispatcher) {
        files.deleteAll()
        novels.clear()
        index.cleared()
    }

    suspend fun space(): StorageSpace = withContext(ioDispatcher) { files.space() }
}

/** What the catalog reads of the downloads, on [ioDispatcher], through the novels the shelf writes. */
private class DownloadedReads(
    private val files: ChapterFiles,
    private val index: DownloadIndex,
    private val novels: DownloadedNovels,
    private val ioDispatcher: CoroutineDispatcher,
) : OfflineShelf {

    override suspend fun chapter(chapterId: Long): ChapterDetailResponse? = withContext(ioDispatcher) {
        index.load()
        index.novelOf(chapterId)?.let { files.readChapter(it, chapterId) }
    }

    override suspend fun chapters(novelId: Long): List<ChapterResponse> =
        withContext(ioDispatcher) { novels.chapters(novelId) }

    override suspend fun novel(novelId: Long): NovelDetailResponse? =
        withContext(ioDispatcher) { files.readNovel(novelId) }
}
