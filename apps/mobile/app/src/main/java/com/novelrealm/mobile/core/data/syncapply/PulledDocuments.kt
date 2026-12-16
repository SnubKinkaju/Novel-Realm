package com.novelrealm.mobile.core.data.syncapply

import com.novelrealm.client.model.SyncCategoryPull
import com.novelrealm.client.model.SyncChapterPull
import com.novelrealm.client.model.SyncNovelPull
import com.novelrealm.mobile.core.data.chapter.ChapterPosition
import com.novelrealm.mobile.core.data.novel.NovelMove
import com.novelrealm.mobile.core.data.sync.PulledValue
import kotlin.time.Instant

private fun instantOf(millis: Long?): Instant? = millis?.let(Instant::fromEpochMilliseconds)

/** The groups of a pulled novel the server holds a value of, aimed at the local row [novelId]. */
internal fun SyncNovelPull.novelValues(novelId: Long): List<PulledValue.OfNovel> = listOfNotNull(
    favorite?.let { PulledValue.NovelFavorite(novelId, instantOf(it.addedAt), it.at) },
    notes?.let { PulledValue.NovelNotes(novelId, it.value, it.at) },
    chapterFlags?.let { PulledValue.NovelChapterFlags(novelId, it.value, it.at) },
    movedTo?.let { move ->
        val target = if (move.source != null && move.url != null) NovelMove(move.source, move.url) else null

        PulledValue.NovelMoved(novelId, target, move.at)
    },
    customCover?.let { PulledValue.NovelCustomCover(novelId, it.sha256, it.at) },
)

internal fun SyncNovelPull.membershipValues(novelId: Long): List<PulledValue.Membership> = categories.map {
    PulledValue.Membership(novelId, it.uuid.toString(), it.member, it.at)
}

/** The marks of a pulled chapter: read, bookmark and the reader's finish. */
internal fun SyncChapterPull.markValues(chapterId: Long): List<PulledValue.OfChapter> = listOfNotNull(
    read?.let { PulledValue.ChapterRead(chapterId, it.value, it.at) },
    bookmark?.let { PulledValue.ChapterBookmark(chapterId, it.value, it.at) },
    finished?.let { PulledValue.ChapterFinished(chapterId, instantOf(it.value), it.at) },
)

internal fun SyncChapterPull.positionValue(chapterId: Long): PulledValue.Position? = position?.let {
    PulledValue.Position(chapterId, ChapterPosition(it.block.toLong(), it.offset.toLong()), it.at)
}

internal fun SyncChapterPull.readingValue(chapterId: Long): PulledValue.HistoryReadAt? = history?.let {
    PulledValue.HistoryReadAt(chapterId, instantOf(it.readAt), it.at)
}

internal fun SyncCategoryPull.categoryValues(): List<PulledValue.OfCategory> {
    val id = uuid.toString()

    return listOfNotNull(
        name?.let { PulledValue.CategoryName(id, it.value, it.at) },
        order?.let { PulledValue.CategoryOrder(id, it.value, it.at) },
        flags?.let { PulledValue.CategoryFlags(id, it.value, it.at) },
        deletedAt?.let { PulledValue.CategoryDeleted(id, it) },
    )
}

/**
 * The newest fetch date the chapters a pull makes may take: before the novel joined the library, and before now, so
 * that none of them counts as news.
 */
internal fun SyncNovelPull.newestFetch(now: Long): Long = minOf(favorite?.addedAt ?: now, now) - 1
