package com.novelrealm.mobile.feature.updates.overview

import com.novelrealm.mobile.core.ui.download.ChapterDownloadTap

sealed interface UpdatesAction {
    data class Refresh(val fromPull: Boolean) : UpdatesAction
    data class RefreshShown(val id: String) : UpdatesAction

    data class OpenChapter(val chapterId: Long) : UpdatesAction
    data class OpenNovel(val novelId: Long) : UpdatesAction

    /** [selected] is what the chapter becomes; a long press also selects the chapters up to the selection. */
    data class Select(val chapterId: Long, val selected: Boolean, val fromLongPress: Boolean) : UpdatesAction
    data class SelectAll(val selected: Boolean) : UpdatesAction
    data object InvertSelection : UpdatesAction
    data object ShowFilter : UpdatesAction
    data object DismissFilter : UpdatesAction

    /** The page is on screen: the count of new chapters the library update announced starts again from zero. */
    data object Seen : UpdatesAction

    /** A tap on the download indicator of a chapter. */
    data class Download(val chapterId: Long, val tap: ChapterDownloadTap) : UpdatesAction
}
