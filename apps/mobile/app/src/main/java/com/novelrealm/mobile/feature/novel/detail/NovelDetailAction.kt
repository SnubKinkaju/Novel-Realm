package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.client.model.ChapterViewRequest
import com.novelrealm.mobile.feature.novel.download.ChapterDownloadRequest
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

sealed interface NovelDetailAction {

    data object Retry : NovelDetailAction

    data object Refresh : NovelDetailAction

    /** The page shows again, back from the reader, where the progress may have changed. */
    data object RefreshProgress : NovelDetailAction

    data class ChapterTitlePattern(val pattern: String) : NovelDetailAction

    data class SetSwipes(val mode: ChapterSwipeMode) : NovelDetailAction

    data class ShowFilters(val open: Boolean) : ChapterViewAction

    data class ApplyView(val account: Boolean, val request: ChapterViewRequest,
        val keepOpen: Boolean = false) : ChapterViewAction

    data object ClearFilters : ChapterViewAction

    data class ChangeFilter(val filter: ChapterListFilter) : ChapterViewAction

    data class ShowSearch(val open: Boolean) : NovelDetailAction

    data class ChangeSelection(val change: ChapterSelectionChange) : NovelDetailAction

    data class MarkChapterRead(val chapterId: Long, val read: Boolean) : NovelDetailAction

    data class MarkSelectedRead(val read: Boolean) : NovelDetailAction

    data object MarkPreviousAsRead : NovelDetailAction

    data class ToggleBookmark(val chapterId: Long) : NovelDetailAction

    data class BookmarkSelected(val bookmarked: Boolean) : NovelDetailAction

    data object DismissListError : NovelDetailAction

    /** A tap on a chapter: it opens the reader, or toggles the chapter in selection mode. */
    data class OpenChapter(val chapterId: Long, val fromTop: Boolean = false) : NovelDetailAction

    data object OpenReviews : NovelDetailAction

    /** Mihon's WebView action: the page of the novel on its site, when the member added its extension. */
    data object OpenWebView : NovelDetailAction

    /** A tap on a genre: searched in the source of the novel when it is added, as in Mihon, else on the server. */
    data class SearchGenre(val name: String, val id: Long) : NovelDetailAction

    /** « Envoyer en message »: the novel goes to the sheet of the root. */
    data object SendTo : NovelDetailAction

    /** Mihon's migration of a novel of the library to another source. */
    data object Migrate : NovelDetailAction

    /** A download of chapters, which the downloads' own ViewModel handles once the screen chose the chapters. */
    data class Download(val request: ChapterDownloadRequest) : NovelDetailAction

    /** An action on the place of the novel in the library, which the library's own ViewModel handles. */
    data class Library(val action: NovelLibraryAction) : NovelDetailAction

    data object Back : NovelDetailAction
}

sealed interface ChapterViewAction : NovelDetailAction
