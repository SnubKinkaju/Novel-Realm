package com.novelrealm.mobile.core.data.sync

import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.novel.NovelMove
import kotlin.time.Instant

/**
 * One group of the member's state as the server holds it, with the stamp it carries, aimed at the local row the sync
 * resolved it to. A category is named by its uuid, which a membership may name before the category itself arrives.
 */
sealed interface PulledValue {
    val at: Long

    sealed interface OfNovel : PulledValue {
        val novelId: Long
    }

    sealed interface OfChapter : PulledValue {
        val chapterId: Long
    }

    sealed interface OfCategory : PulledValue {
        val uuid: String
    }

    data class NovelFavorite(override val novelId: Long, val value: Instant?, override val at: Long) : OfNovel

    data class NovelNotes(override val novelId: Long, val value: String, override val at: Long) : OfNovel

    data class NovelChapterFlags(override val novelId: Long, val value: Long, override val at: Long) : OfNovel

    data class NovelMoved(override val novelId: Long, val value: NovelMove?, override val at: Long) : OfNovel

    data class NovelCustomCover(override val novelId: Long, val value: String?, override val at: Long) : OfNovel

    data class ChapterRead(override val chapterId: Long, val value: Boolean, override val at: Long) : OfChapter

    data class ChapterBookmark(override val chapterId: Long, val value: Boolean, override val at: Long) : OfChapter

    data class ChapterFinished(override val chapterId: Long, val value: Instant?, override val at: Long) : OfChapter

    data class Position(override val chapterId: Long, val value: ChapterPosition, override val at: Long) : OfChapter

    data class HistoryReadAt(override val chapterId: Long, val value: Instant?, override val at: Long) : OfChapter

    data class CategoryName(override val uuid: String, val value: String, override val at: Long) : OfCategory

    data class CategoryOrder(override val uuid: String, val value: Long, override val at: Long) : OfCategory

    data class CategoryFlags(override val uuid: String, val value: Long, override val at: Long) : OfCategory

    /** A deletion is final: [at] is when it happened, and no later value brings the category back. */
    data class CategoryDeleted(override val uuid: String, override val at: Long) : OfCategory

    data class Membership(val novelId: Long, val categoryUuid: String, val value: Boolean, override val at: Long) :
        PulledValue

    data class Preference(val key: String, val value: String, override val at: Long) : PulledValue
}

/**
 * The server's answer for a group this device pushed: its value and stamp win if the row is still at [syncVersion],
 * the version collected for the push, whatever their order, so that a stamp the server lowered comes back here.
 */
data class EchoedValue(val value: PulledValue, val syncVersion: Long)
