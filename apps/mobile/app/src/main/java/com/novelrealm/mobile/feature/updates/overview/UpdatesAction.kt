package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap

sealed interface UpdatesAction {
    data object Refresh : UpdatesAction

    /** The list shown again: it refreshes without the pull indicator, which answers the member's own pull. */
    data object Resume : UpdatesAction
    data class OpenNovel(val novelId: Long) : UpdatesAction
    data class OpenChapter(val novelId: Long, val chapterId: Long) : UpdatesAction

    /** [extend] selects every update between the last one selected and this one, as Mihon's long press. */
    data class Select(val chapterId: Long, val extend: Boolean = false) : UpdatesAction
    data object SelectAll : UpdatesAction
    data object InvertSelection : UpdatesAction
    data object ClearSelection : UpdatesAction
    data class Download(val chapterId: Long, val tap: ChapterDownloadTap) : UpdatesAction
    data object DownloadSelected : UpdatesAction
    data object DeleteSelected : UpdatesAction
    data class MarkSelectedRead(val read: Boolean) : UpdatesAction
    data class BookmarkSelected(val bookmarked: Boolean) : UpdatesAction

    /** The snackbar of a failed refresh went away. */
    data class MessageShown(val id: String) : UpdatesAction
}
