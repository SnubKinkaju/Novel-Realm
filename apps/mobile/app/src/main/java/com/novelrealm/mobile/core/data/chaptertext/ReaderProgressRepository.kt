package com.novelrealm.mobile.core.data.chaptertext

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterListRepository
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.chapter.PositionRepository
import com.novelrealm.mobile.core.data.chaptermark.FinishChapter
import com.novelrealm.mobile.core.data.chaptermark.UpdateChapter
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.history.UpsertHistory
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.syncprofile.ProfileWrites
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.core.preference.settings.BasePreferences
import com.novelrealm.mobile.core.preference.settings.DownloadPreferences

/**
 * What the reader asks of the downloads, which decide as Mihon's reader does: the chapters after [next] to fetch ahead
 * of [current], the chapter to delete once [finished] is read, and, as it closes, the deletion of those kept. A chapter
 * opened leaves the queue while it is read, and comes back first when the reader closes before it is read.
 */
interface ReaderDownloads {
    suspend fun downloadAhead(novel: Novel, current: Chapter, next: Chapter)

    /** Takes [chapterId] out of the queue; whether it was queued. */
    suspend fun cancelQueued(chapterId: Long): Boolean

    /** Queues [chapterId] before the rest of the queue. */
    suspend fun queueFirst(chapterId: Long)

    suspend fun deleteAfterRead(novel: Novel, chapters: List<Chapter>, finished: Chapter)

    suspend fun deletePending()
}

/**
 * The writes of the reader, each one an interactor of the profile's database; [chapterList] keeps the number of
 * paragraphs of a chapter shown, which the rows divide its position by.
 */
class ProgressWrites(
    val positions: PositionRepository,
    val finishChapter: FinishChapter,
    val updateChapter: UpdateChapter,
    val upsertHistory: UpsertHistory,
    val chapterList: ChapterListRepository,
)

/** The member's settings the reader's writes follow. */
class ProgressPreferences(
    val base: BasePreferences,
    val library: LibraryPreferences,
    val download: DownloadPreferences,
)

/**
 * What the reader records, as Mihon's reader records it: the position, the finish of a chapter, a bookmark and the
 * reading time, each one local write. [launch] queues them on the profile's [queue], in the order they were made, so
 * that those made as the reader closes land after it closed, and in the profile the reader opened in: a switch of
 * profile waits for them, and drops one the closing reader makes once the other profile is open, since its chapter
 * ids name rows of the other file.
 */
class ReaderProgressRepository(
    private val queue: ProfileWrites,
    private val writes: ProgressWrites,
    val preferences: ProgressPreferences,
    val downloads: ReaderDownloads,
) {

    /** Whether the member reads without leaving a trace: no position, no finish, no history. */
    val incognito: Boolean get() = preferences.base.incognitoMode.get()

    /** The profile open now, which a reader takes as it opens: its writes land there or nowhere. */
    fun generation(): Long? = queue.generation()

    fun launch(write: suspend ReaderProgressRepository.() -> Unit) {
        queue.launch { write() }
    }

    /** Queues [write] for the profile of [generation], dropped once another profile is open. */
    fun launch(generation: Long?, write: suspend ReaderProgressRepository.() -> Unit) {
        queue.launch(generation) { write() }
    }

    suspend fun savePosition(chapterId: Long, position: ChapterPosition) =
        writes.positions.setPosition(chapterId, position)

    /** Marks [chapterId] read and finished: the reader's finish, the only write of the time it was finished. */
    suspend fun finish(chapterId: Long) = writes.finishChapter.await(chapterId)

    suspend fun setBookmark(chapterId: Long, bookmark: Boolean) =
        writes.updateChapter.await(ChapterUpdate(chapterId) { this.bookmark = bookmark })

    /** Marks read every chapter of [chapters] unread under the number of [finished], when the member asked for it. */
    suspend fun markDuplicatesRead(finished: Chapter, chapters: List<Chapter>) {
        val asked = preferences.library.markDuplicateReadChapterAsRead.get()
            .contains(LibraryPreferences.MARK_DUPLICATE_CHAPTER_READ_EXISTING)

        if (!asked || !finished.isRecognizedNumber) return

        val duplicates = chapters.filter {
            it.id != finished.id && !it.read && it.isRecognizedNumber && it.chapterNumber == finished.chapterNumber
        }

        if (duplicates.isEmpty()) return

        writes.updateChapter.awaitAll(duplicates.map { ChapterUpdate(it.id) { read = true } })
    }

    suspend fun saveHistory(update: HistoryUpdate) = writes.upsertHistory.await(update)

    suspend fun setBlockCount(chapterId: Long, blockCount: Long) =
        writes.chapterList.setBlockCount(chapterId, blockCount)
}
