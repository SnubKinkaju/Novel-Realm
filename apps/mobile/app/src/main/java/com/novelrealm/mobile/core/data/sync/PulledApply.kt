package com.novelrealm.mobile.core.data.sync

import app.cash.sqldelight.async.coroutines.awaitAsOne
import com.novelrealm.mobile.core.data.sync.PulledValue.OfCategory
import com.novelrealm.mobile.core.data.sync.PulledValue.OfChapter
import com.novelrealm.mobile.core.data.sync.PulledValue.OfNovel
import com.novelrealm.mobile.core.database.write.WriteScope

/**
 * Applies a pulled value when its stamp is newer than the row's, or equal with another value, so that two devices
 * that saw the same stamps settle on one value. It copies the server's stamp and never marks the row for the sync: a
 * pull never comes back as a push.
 */
internal suspend fun WriteScope.applyPulled(value: PulledValue) {
    when (value) {
        is OfNovel -> applyNovel(value)
        is OfChapter -> applyChapter(value)
        is OfCategory -> applyCategory(value)
        is PulledValue.Membership -> database.novel_categoryQueries.fromSync(
            novelId = value.novelId,
            categoryId = categoryIdOf(value.categoryUuid),
            member = value.value,
            at = value.at,
        )
        is PulledValue.Preference -> database.synced_preferenceQueries.fromSync(value.key, value.value, value.at)
    }

    observe(value.at)
}

/** The local id of the category [uuid], a hidden placeholder until the category itself arrives. */
internal suspend fun WriteScope.categoryIdOf(uuid: String): Long {
    database.categoryQueries.insertPlaceholder(uuid)

    return database.categoryQueries.getCategoryByUuid(uuid).awaitAsOne().id
}

private suspend fun WriteScope.applyNovel(value: OfNovel) {
    val queries = database.novelQueries

    when (value) {
        is PulledValue.NovelFavorite -> queries.favoriteFromSync(value.value, value.at, value.novelId)
        is PulledValue.NovelNotes -> queries.notesFromSync(value.value, value.at, value.novelId)
        is PulledValue.NovelChapterFlags -> queries.chapterFlagsFromSync(value.value, value.at, value.novelId)
        is PulledValue.NovelMoved ->
            queries.movedFromSync(value.value?.source, value.value?.url, value.at, value.novelId)
        is PulledValue.NovelCustomCover -> queries.coverFromSync(value.value, value.at, value.novelId)
    }
}

private suspend fun WriteScope.applyChapter(value: OfChapter) {
    val queries = database.chapterQueries

    when (value) {
        is PulledValue.ChapterRead -> queries.readFromSync(value.value, value.at, value.chapterId)
        is PulledValue.ChapterBookmark -> queries.bookmarkFromSync(value.value, value.at, value.chapterId)
        is PulledValue.ChapterFinished -> queries.finishedFromSync(value.value, value.at, value.chapterId)
        is PulledValue.Position -> database.chapter_positionQueries.fromSync(
            chapterId = value.chapterId,
            block = value.value.block,
            blockOffset = value.value.blockOffset,
            at = value.at,
        )
        is PulledValue.HistoryReadAt -> database.historyQueries.readAtFromSync(value.value, value.at, value.chapterId)
    }
}

private suspend fun WriteScope.applyCategory(value: OfCategory) {
    val queries = database.categoryQueries

    queries.insertPlaceholder(value.uuid)

    when (value) {
        is PulledValue.CategoryName -> queries.nameFromSync(value.value, value.at, value.uuid)
        is PulledValue.CategoryOrder -> queries.orderFromSync(value.value, value.at, value.uuid)
        is PulledValue.CategoryFlags -> queries.flagsFromSync(value.value, value.at, value.uuid)
        is PulledValue.CategoryDeleted -> queries.deletedFromSync(value.at, value.uuid)
    }
}
