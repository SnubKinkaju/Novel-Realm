package com.novelrealm.mobile.core.data.offline

import com.novelrealm.client.model.ChapterDetailResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The folders of the downloaded novels, each written by one writer at a time: the parallel downloads of a novel take
 * its lock in turn, so that none loses the entry of another. The list of the chapters of a novel stays in memory and
 * reaches the disk once per batch, through [flush], rather than after each chapter; a list the process did not live
 * to write is rebuilt from the chapter files when it is next read. Every call blocks on the disk: the callers run it
 * on the IO dispatcher.
 */
class DownloadedNovels(private val files: ChapterFiles) {

    private val locks = ConcurrentHashMap<Long, Mutex>()
    private val lists = ConcurrentHashMap<Long, ChapterList>()
    private val unwritten = ConcurrentHashMap<Long, NovelDetailResponse>()

    /**
     * A novel file the disk refuses, a full storage for one, throws nothing here: the novel waits in memory and is
     * written again with its next chapter, whose write then fails as a refused chapter does.
     */
    suspend fun saveNovel(novel: NovelDetailResponse): Unit = withNovel(novel.id) {
        try {
            files.writeNovel(novel)
            unwritten.remove(novel.id)
        } catch (_: IOException) {
            unwritten[novel.id] = novel
        }
    }

    /** The chapter is on the device once its file is written: a list the disk refuses later does not undo it. */
    suspend fun saveChapter(chapter: ChapterDetailResponse) = withNovel(chapter.novelId) {
        val list = list(chapter.novelId)

        unwritten[chapter.novelId]?.let { novel ->
            files.writeNovel(novel)
            unwritten.remove(novel.id)
        }

        files.writeChapter(chapter)
        list.add(chapter.summary())
    }

    /** The downloaded chapters of a novel, in the order of their numbers. */
    suspend fun chapters(novelId: Long): List<ChapterResponse> = withNovel(novelId) { list(novelId).sorted() }

    /** Writes the list of the novel if it changed since it was last written; false when the disk refused it. */
    suspend fun flush(novelId: Long): Boolean = withNovel(novelId) {
        lists[novelId]?.writeTo(files, novelId) ?: true
    }

    suspend fun flushAll() = ArrayList(lists.keys).forEach { flush(it) }

    /** A novel left with no chapter loses its folder, its novel file with it. */
    suspend fun delete(novelId: Long, chapterIds: Collection<Long>) {
        withNovel(novelId) { remove(novelId, chapterIds) }
    }

    /** Forgets the lists and the novels in memory, once the folders are gone. */
    fun clear() {
        lists.clear()
        unwritten.clear()
    }

    private suspend fun <T> withNovel(novelId: Long, action: () -> T): T =
        locks.getOrPut(novelId) { Mutex() }.withLock(action = action)

    private fun remove(novelId: Long, chapterIds: Collection<Long>) {
        val list = list(novelId)

        files.deleteChapterFiles(novelId, chapterIds)
        list.remove(chapterIds)

        if (list.isEmpty && files.chapterIds(novelId).isEmpty()) {
            files.deleteNovel(novelId)
            lists.remove(novelId)
        } else {
            list.writeTo(files, novelId)
        }
    }

    private fun list(novelId: Long): ChapterList =
        lists.getOrPut(novelId) { files.loadList(novelId).also { it.writeTo(files, novelId) } }
}

/** The list as its file holds it, less the chapters no longer on the device, plus those it lacks. */
private fun ChapterFiles.loadList(novelId: Long): ChapterList {
    val onDevice = chapterIds(novelId)
    val listed = readList(novelId)
    val entries = listed.filter { it.id in onDevice }.associateByTo(HashMap()) { it.id }
    val missing = onDevice.filterNot { it in entries }

    deletePartials(novelId)
    missing.forEach { id -> readSummary(novelId, id)?.let { entries[id] = it } }

    return ChapterList(entries, changed = missing.isNotEmpty() || entries.size != listed.size)
}

/** The chapters of one novel by id, and whether they changed since the list was last written. */
private class ChapterList(private val entries: MutableMap<Long, ChapterResponse>, var changed: Boolean) {

    val isEmpty: Boolean get() = entries.isEmpty()

    fun add(chapter: ChapterResponse) {
        entries[chapter.id] = chapter
        changed = true
    }

    fun remove(chapterIds: Collection<Long>) {
        if (entries.keys.removeAll(chapterIds.toSet())) changed = true
    }

    fun sorted(): List<ChapterResponse> = entries.values.sortedWith(ChapterFiles.chapterOrder)

    /** Writes the list to [files] if it changed since it was last written; false when the disk refused it. */
    fun writeTo(files: ChapterFiles, novelId: Long): Boolean {
        if (!changed) return true

        return try {
            files.writeList(novelId, sorted())
            changed = false
            true
        } catch (_: IOException) {
            false
        }
    }
}
