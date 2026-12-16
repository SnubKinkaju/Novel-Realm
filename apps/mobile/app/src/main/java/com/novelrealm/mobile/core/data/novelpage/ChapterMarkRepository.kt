package com.novelrealm.mobile.core.data.novelpage

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterUpdate
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.data.novelchange.ChapterFlags
import com.novelrealm.mobile.core.preference.library.LibraryPreferences

/** A change of one of the chapter list settings of a novel, as Mihon's chapter settings dialog makes them. */
sealed interface ChapterFlagChange {
    data class UnreadFilter(val flag: Long) : ChapterFlagChange
    data class BookmarkFilter(val flag: Long) : ChapterFlagChange
    data class DisplayMode(val flag: Long) : ChapterFlagChange
    data class DownloadedFilter(val flag: Long) : ChapterFlagChange

    /** A sort, ascending; the same sort again flips its direction. */
    data class Sorting(val flag: Long) : ChapterFlagChange

    /** Every filter off, in one write. */
    data object ClearFilters : ChapterFlagChange
}

private const val FILTER_MASK = Novel.CHAPTER_UNREAD_MASK or Novel.CHAPTER_DOWNLOADED_MASK or
    Novel.CHAPTER_BOOKMARKED_MASK

/**
 * The marks of a novel's chapters and the settings of its list, each one local write: a batch of read marks is one
 * UPDATE, and a setting one write of the novel's row. [listing] holds the downloads of the chapters.
 */
class ChapterMarkRepository internal constructor(
    private val interactors: NovelInteractors,
    private val library: LibraryPreferences,
    private val listing: () -> ChapterDownloads,
) {

    /** Where the chapters stand in the downloads, and the downloads the page asks for. */
    val downloads: ChapterDownloads get() = listing()

    /** Queues the [chapters] of [novel] not downloaded yet, as Mihon's download of a selection or a swipe. */
    suspend fun download(novel: Novel, chapters: List<Chapter>) = downloads.download(novel, chapters)

    suspend fun setRead(chapters: List<Chapter>, read: Boolean) {
        interactors.setReadStatus.await(read, chapters)
    }

    /** Bookmarks [chapters], or takes their bookmark off, skipping those already so. */
    suspend fun setBookmark(chapters: List<Chapter>, bookmarked: Boolean) {
        val changed = chapters.filterNot { it.bookmark == bookmarked }

        if (changed.isNotEmpty()) interactors.updateChapter.awaitAll(changed.map { ChapterUpdate(it.id) {
            bookmark = bookmarked
        } })
    }

    suspend fun setFlag(novel: Novel, change: ChapterFlagChange) {
        val flags = interactors.setNovelChapterFlags

        when (change) {
            is ChapterFlagChange.UnreadFilter -> flags.awaitSetUnreadFilter(novel, change.flag)
            is ChapterFlagChange.BookmarkFilter -> flags.awaitSetBookmarkFilter(novel, change.flag)
            is ChapterFlagChange.DisplayMode -> flags.awaitSetDisplayMode(novel, change.flag)
            is ChapterFlagChange.DownloadedFilter -> flags.awaitSetDownloadedFilter(novel, change.flag)
            is ChapterFlagChange.Sorting -> flags.awaitSetSortingModeOrFlipOrder(novel, change.flag)
            ChapterFlagChange.ClearFilters -> interactors.updateNovel.await(NovelUpdate(novel.id) {
                chapterFlags = novel.chapterFlags and FILTER_MASK.inv()
            })
        }
    }

    /** Gives a novel outside the library the default settings, as Mihon does on opening its screen. */
    suspend fun applyDefaultsIfNeeded(novel: Novel) {
        if (novel.favorite || novel.chapterFlags == defaults().toLong()) return

        interactors.setNovelDefaultChapterFlags.await(novel)
    }

    suspend fun resetToDefault(novel: Novel) = interactors.setNovelDefaultChapterFlags.await(novel)

    /** Mihon's "set as default": [novel]'s settings become those of new novels, and of the library if asked. */
    suspend fun saveAsDefault(novel: Novel, applyToLibrary: Boolean) {
        with(library) {
            filterChapterByRead.set(novel.chapterFlags and Novel.CHAPTER_UNREAD_MASK)
            filterChapterByDownloaded.set(novel.chapterFlags and Novel.CHAPTER_DOWNLOADED_MASK)
            filterChapterByBookmarked.set(novel.chapterFlags and Novel.CHAPTER_BOOKMARKED_MASK)
            sortChapterBySourceOrNumber.set(novel.sorting)
            displayChapterByNameOrNumber.set(novel.displayMode)
            sortChapterByAscendingOrDescending.set(novel.chapterFlags and Novel.CHAPTER_SORT_DIR_MASK)
        }

        if (applyToLibrary) interactors.setNovelDefaultChapterFlags.awaitAll()
    }

    private fun defaults() = with(library) {
        ChapterFlags(
            unreadFilter = filterChapterByRead.get(),
            downloadedFilter = filterChapterByDownloaded.get(),
            bookmarkedFilter = filterChapterByBookmarked.get(),
            sortingMode = sortChapterBySourceOrNumber.get(),
            sortingDirection = sortChapterByAscendingOrDescending.get(),
            displayMode = displayChapterByNameOrNumber.get(),
        )
    }
}
