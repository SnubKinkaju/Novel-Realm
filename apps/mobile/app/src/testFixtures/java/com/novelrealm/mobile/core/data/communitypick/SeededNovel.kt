package com.novelrealm.mobile.core.data.communitypick

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.history.HistoryRepository
import com.novelrealm.mobile.core.data.history.HistoryUpdate
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.SEED_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import kotlin.time.Instant

/** A novel of the phone and its chapters, numbered from 1. */
data class SeededNovel(val novel: Novel, val chapters: List<Chapter>) {
    fun chapter(number: Int): Chapter = chapters.first { it.chapterNumber == number.toDouble() }
}

/** Stores a novel of [count] chapters, its chapter [read] read last when there is one. */
suspend fun DatabaseFixture.readNovel(title: String, count: Int, read: Int? = null,
    favorite: Boolean = true): SeededNovel {
    val novel = novel(title, favorite = favorite)
    val seeded = SeededNovel(novel, chapters(novel.id, count))

    read?.let { markRead(seeded.chapter(it)) }

    return seeded
}

/** Writes the history of [chapter], read last at [at]. */
suspend fun DatabaseFixture.markRead(chapter: Chapter, at: Instant = SEED_TIME) =
    HistoryRepository(handler).upsertHistory(HistoryUpdate(chapter.id, at, 0))

/** Gives the novel [novelId] the server's ids, as the link lane does once the server knows it. */
suspend fun DatabaseFixture.linkNovel(novelId: Long, serverNovelId: Long, serverEditionId: Long = serverNovelId) =
    handler.write { database.novel_linkQueries.upsertIds(novelId, serverNovelId, serverEditionId) }

suspend fun DatabaseFixture.linkChapter(chapterId: Long, serverChapterId: Long, ordinal: Long = 1) =
    handler.write { database.chapter_linkQueries.upsert(chapterId, serverChapterId, ordinal) }

/** A shelf of the phone, its server's id [serverId] as the sync gives it, or none for a shelf made offline. */
suspend fun DatabaseFixture.shelf(name: String, novelIds: List<Long>, serverId: Long? = null): Category {
    val categories = CategoryRepository(handler)

    categories.insert(NewCategory(name, 0))

    val shelf = categories.getAll().single { it.name == name }

    novelIds.forEach { NovelCategoryRepository(handler).setNovelCategories(it, listOf(shelf.id)) }
    serverId?.let { handler.write { database.categoryQueries.setServerId(it, shelf.uuid) } }

    return shelf
}
