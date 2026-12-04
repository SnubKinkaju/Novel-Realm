package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

sealed interface NovelDetailAction {

    data object Retry : NovelDetailAction

    /** The page shows again, back from the reader, where the progress may have changed. */
    data object RefreshProgress : NovelDetailAction

    data object ToggleSortOrder : NovelDetailAction

    data class ChangeSelection(val change: ChapterSelectionChange) : NovelDetailAction

    data class MarkChapterRead(val chapterId: Long, val read: Boolean) : NovelDetailAction

    data class MarkAllRead(val read: Boolean) : NovelDetailAction

    data class MarkSelectedRead(val read: Boolean) : NovelDetailAction

    /** Marks read every chapter up to this one, by chapter number. */
    data class MarkReadUpTo(val chapterId: Long) : NovelDetailAction

    data object MarkReadUpToSelection : NovelDetailAction

    data class ToggleBookmark(val chapterId: Long) : NovelDetailAction

    data class BookmarkSelected(val bookmarked: Boolean) : NovelDetailAction

    /** A tap on a chapter: it opens the reader, or toggles the chapter in selection mode. */
    data class OpenChapter(val chapterId: Long) : NovelDetailAction

    data object OpenReviews : NovelDetailAction

    /** An action on the place of the novel in the library, which the library's own ViewModel handles. */
    data class Library(val action: NovelLibraryAction) : NovelDetailAction

    data object Back : NovelDetailAction
}
