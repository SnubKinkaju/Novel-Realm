package com.novelrealm.mobile.core.data.offline

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.session.AccountKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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
 * The catalog's reads wait for a change of account [closing] announced, until [open] reached it.
 */
class DownloadedShelf private constructor(
    private val files: ChapterFiles,
    private val index: DownloadIndex,
    private val ioDispatcher: CoroutineDispatcher,
    private val folders: AccountFolders?,
    private val reads: DownloadedReads,
) : OfflineShelf by reads {

    /** Without [folders], where each account keeps its chapters, the folder of [files] serves every account. */
    constructor(
        files: ChapterFiles,
        index: DownloadIndex,
        ioDispatcher: CoroutineDispatcher,
        folders: AccountFolders? = null,
    ) : this(files, index, ioDispatcher, folders, DownloadedReads(files, index, DownloadedNovels(files), ioDispatcher))

    private val novels = reads.novels

    /** The ids of the downloaded chapters, by novel. */
    val downloaded: StateFlow<Map<Long, Set<Long>>> = index.chapters

    suspend fun load() = withContext(ioDispatcher) { index.load() }

    /** The account changes: the catalog's reads wait for the [open] that follows. */
    fun closing() = reads.closing()

    /** The chapters of [account] from now on, or none signed out: the index reads its folder. */
    suspend fun open(account: AccountKey?) = withContext(ioDispatcher) {
        try {
            folders?.chapters(account)?.let { folder ->
                novels.clear()
                files.open(folder)
                index.reset()
                index.load()
            }
        } finally {
            reads.opened()
        }
    }

    /** The account was deleted, once the shelf left it. */
    suspend fun forget(account: AccountKey) = withContext(ioDispatcher) { folders?.delete(account) }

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

/**
 * What the catalog reads of the downloads, on [ioDispatcher], through the [novels] the shelf writes, once no change of
 * account announced by [closing] waits for its [opened].
 */
private class DownloadedReads(
    private val files: ChapterFiles,
    private val index: DownloadIndex,
    val novels: DownloadedNovels,
    private val ioDispatcher: CoroutineDispatcher,
) : OfflineShelf {

    private val switching = MutableStateFlow(0)

    fun closing() = switching.update { it + 1 }

    fun opened() = switching.update { (it - 1).coerceAtLeast(0) }

    override suspend fun chapter(chapterId: Long): ChapterDetailResponse? = settled {
        index.load()
        index.novelOf(chapterId)?.let { files.readChapter(it, chapterId) }
    }

    override suspend fun chapters(novelId: Long): List<ChapterResponse> = settled { novels.chapters(novelId) }

    override suspend fun novel(novelId: Long): NovelDetailResponse? = settled { files.readNovel(novelId) }

    private suspend fun <T> settled(read: suspend () -> T): T {
        switching.first { it == 0 }

        return withContext(ioDispatcher) { read() }
    }
}
