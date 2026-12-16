package com.novelrealm.mobile.feature.library.pipeline

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.novel.LibraryNovel
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.preference.library.LibrarySort
import kotlin.time.Instant

/** The chapter counts of a novel of the tests: its listed, read and bookmarked chapters. */
data class Counts(val total: Long = 0, val read: Long = 0, val bookmarks: Long = 0)

/** Where a novel of the tests sits: its categories, the default one unless given, and when it was read last. */
data class Shelving(val categories: List<Long> = listOf(Category.UNCATEGORIZED_ID), val lastRead: Instant? = null)

/** A novel of the library of the tests, read from site "Site" in English. */
fun libraryItem(id: Long, title: String, counts: Counts = Counts(), shelving: Shelving = Shelving()): LibraryItem {
    val novel = LibraryNovel(networkNovel(title).copy(id = id), shelving.categories, counts.total, counts.read,
        counts.bookmarks, null, null, shelving.lastRead)

    return LibraryItem(novel, 0, novel.unreadCount, "Site", "en", LibraryItem.Badges(0, novel.unreadCount, "en"))
}

/** A category of the tests, ordered as [order], kept in [sort]. */
fun category(id: Long, name: String, order: Long = id, sort: LibrarySort = LibrarySort.default) =
    Category(id, "uuid-$id", name, order, sort.flag)
