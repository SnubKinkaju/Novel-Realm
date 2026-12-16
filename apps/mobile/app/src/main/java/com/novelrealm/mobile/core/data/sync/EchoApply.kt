package com.novelrealm.mobile.core.data.sync

import com.novelrealm.mobile.core.data.sync.PulledValue.OfCategory
import com.novelrealm.mobile.core.data.sync.PulledValue.OfChapter
import com.novelrealm.mobile.core.data.sync.PulledValue.OfNovel
import com.novelrealm.mobile.core.database.write.WriteScope

/**
 * Applies the server's answer to a pushed group: its value and stamp, whatever their order, if the row has not changed
 * since it was collected; a row the member changed meanwhile keeps its value and stays marked for the next push.
 */
internal suspend fun WriteScope.applyEchoed(echoed: EchoedValue) {
    val value = echoed.value
    val version = echoed.syncVersion

    when (value) {
        is OfNovel -> echoNovel(value, version)
        is OfChapter -> echoChapter(value, version)
        is OfCategory -> echoCategory(value, version)
        is PulledValue.Membership -> database.novel_categoryQueries.fromEcho(
            member = value.value,
            at = value.at,
            novelId = value.novelId,
            categoryId = categoryIdOf(value.categoryUuid),
            syncVersion = version,
        )
        is PulledValue.Preference ->
            database.synced_preferenceQueries.fromEcho(value.value, value.at, value.key, version)
    }

    observe(value.at)
}

private suspend fun WriteScope.echoNovel(value: OfNovel, version: Long) {
    val queries = database.novelQueries

    when (value) {
        is PulledValue.NovelFavorite -> queries.favoriteFromEcho(value.value, value.at, value.novelId, version)
        is PulledValue.NovelNotes -> queries.notesFromEcho(value.value, value.at, value.novelId, version)
        is PulledValue.NovelChapterFlags -> queries.chapterFlagsFromEcho(value.value, value.at, value.novelId, version)
        is PulledValue.NovelMoved -> queries.movedFromEcho(
            source = value.value?.source,
            url = value.value?.url,
            at = value.at,
            id = value.novelId,
            syncVersion = version,
        )
        is PulledValue.NovelCustomCover -> queries.coverFromEcho(value.value, value.at, value.novelId, version)
    }
}

private suspend fun WriteScope.echoChapter(value: OfChapter, version: Long) {
    val queries = database.chapterQueries

    when (value) {
        is PulledValue.ChapterRead -> queries.readFromEcho(value.value, value.at, value.chapterId, version)
        is PulledValue.ChapterBookmark -> queries.bookmarkFromEcho(value.value, value.at, value.chapterId, version)
        is PulledValue.ChapterFinished -> queries.finishedFromEcho(value.value, value.at, value.chapterId, version)
        is PulledValue.Position -> database.chapter_positionQueries.fromEcho(
            block = value.value.block,
            blockOffset = value.value.blockOffset,
            at = value.at,
            chapterId = value.chapterId,
            syncVersion = version,
        )
        is PulledValue.HistoryReadAt ->
            database.historyQueries.readAtFromEcho(value.value, value.at, value.chapterId, version)
    }
}

private suspend fun WriteScope.echoCategory(value: OfCategory, version: Long) {
    val queries = database.categoryQueries

    when (value) {
        is PulledValue.CategoryName -> queries.nameFromEcho(value.value, value.at, value.uuid, version)
        is PulledValue.CategoryOrder -> queries.orderFromEcho(value.value, value.at, value.uuid, version)
        is PulledValue.CategoryFlags -> queries.flagsFromEcho(value.value, value.at, value.uuid, version)
        is PulledValue.CategoryDeleted -> queries.deletedFromSync(value.at, value.uuid)
    }
}
