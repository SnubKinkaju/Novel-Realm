package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.history.HistoryWithRelations

sealed interface HistoryAction {
    /** The query of the search, null once it closes. */
    data class Search(val query: String?) : HistoryAction

    /** Opens the chapter to read after [chapterId] of [novelId]: itself while it is not read through. */
    data class Resume(val novelId: Long, val chapterId: Long) : HistoryAction

    /** Opens the chapter to read after the last reading of History, as a new tap on its tab asks. */
    data object ResumeLast : HistoryAction
    data object Opened : HistoryAction
    data class OpenNovel(val novelId: Long) : HistoryAction
    data class ShowDialog(val dialog: HistoryDialog) : HistoryAction
    data object DismissDialog : HistoryAction

    /** Removes [history] from History, or the whole novel when [everything]. */
    data class Remove(val history: HistoryWithRelations, val everything: Boolean) : HistoryAction
    data object RemoveAll : HistoryAction
    data class NoticeShown(val id: String) : HistoryAction
}
