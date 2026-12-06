package com.novelrealm.mobile.feature.history.overview

import com.novelrealm.mobile.core.data.history.HiddenReading

sealed interface HistoryAction {
    data object OpenExplore : HistoryAction
    /** The page shows again: it reloads only when what it holds is stale. */
    data object Resume : HistoryAction
    data object Refresh : HistoryAction
    data object Disconnected : HistoryAction
    data object LoadMore : HistoryAction
    data object CancelClear : HistoryAction
    data object AskClearAll : HistoryAction
    data class Hide(val chapterId: Long, val readAt: String) : HistoryAction
    data class Resolve(val reading: HiddenReading, val undo: Boolean) : HistoryAction
    data class AskClearEntry(val chapterId: Long) : HistoryAction
    data class ConfirmClear(val wholeNovel: Boolean = false) : HistoryAction
    data class AddToLibrary(val novelId: Long) : HistoryAction
    data class OpenNovel(val novelId: Long) : HistoryAction
    data class OpenReader(val novelId: Long, val chapterId: Long) : HistoryAction
}
