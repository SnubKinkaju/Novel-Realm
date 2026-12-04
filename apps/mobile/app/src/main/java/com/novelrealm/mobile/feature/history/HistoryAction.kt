package com.novelrealm.mobile.feature.history

sealed interface HistoryAction {

    data object Refresh : HistoryAction

    data object LoadMore : HistoryAction

    data object ClearAll : HistoryAction

    /** Removes every entry of the novel. */
    data class ClearNovel(val novelId: Long) : HistoryAction

    data class OpenReader(val novelId: Long, val chapterId: Long) : HistoryAction
}
