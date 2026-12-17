package com.novelrealm.mobile.feature.novel.overview

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novelpage.ChapterFlagChange
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap
import com.novelrealm.mobile.core.ui.download.DownloadAmount

/** What the page of a novel asks of its view model. */
sealed interface NovelAction {
    sealed interface LibraryEdit : NovelAction

    data object Favorite : LibraryEdit
    data class ConfirmRemoval(val deleteDownloads: Boolean) : LibraryEdit
    data object AddDespiteDuplicates : LibraryEdit
    data object EditCategories : LibraryEdit
    data class SetCategories(val categoryIds: List<Long>) : LibraryEdit

    data object Refresh : NovelAction
    data object Retry : NovelAction
    data class SetFetchInterval(val days: Int) : NovelAction
    data class ShowDialog(val dialog: NovelDialog?) : NovelAction
    data class NoticeDone(val id: String, val result: NrNoticeResult) : NovelAction
    data class Select(val chapterId: Long, val selected: Boolean, val fromLongPress: Boolean) : NovelAction
    data class SelectAll(val select: Boolean) : NovelAction
    data object InvertSelection : NovelAction
    data class MarkSelectedRead(val read: Boolean) : NovelAction
    data class BookmarkSelected(val bookmarked: Boolean) : NovelAction
    data object MarkPreviousRead : NovelAction
    data object DownloadSelected : NovelAction
    data class DeleteSelected(val chapterIds: Set<Long>) : NovelAction

    /** A tap on the download indicator of [chapter]. */
    data class DownloadChapter(val chapter: Chapter, val tap: ChapterDownloadTap) : NovelAction

    /** A choice of the download menu of the bar; [custom] is the number typed for the custom one. */
    data class DownloadNext(val amount: DownloadAmount, val custom: Int = 0) : NovelAction
    data class Swipe(val chapter: Chapter, val swipe: ChapterSwipe) : NovelAction
    data class ChangeChapters(val change: ChapterFlagChange) : NovelAction
    data class SetChapterDefaults(val applyToLibrary: Boolean) : NovelAction
    data object ResetChapterSettings : NovelAction
}
