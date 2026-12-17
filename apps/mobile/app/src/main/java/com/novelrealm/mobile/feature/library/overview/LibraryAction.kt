package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.ui.download.DownloadAmount

/** What the library's screen asks of its view model: Mihon's public functions of `LibraryViewModel`, one case each. */
sealed interface LibraryAction {
    data class Refresh(val categoryId: Long?, val fromPull: Boolean) : LibraryAction
    data class RefreshShown(val id: String) : LibraryAction

    data class Search(val query: String?) : LibraryAction

    data class ChangePage(val index: Int) : LibraryAction

    /** A change of the selection alone. */
    sealed interface Selecting : LibraryAction

    data class ToggleSelection(val categoryId: Long, val novelId: Long) : Selecting

    data class ToggleRangeSelection(val categoryId: Long, val novelId: Long) : Selecting

    data object SelectAll : Selecting

    data object InvertSelection : Selecting

    data object ClearSelection : Selecting

    data object ShowSettings : LibraryAction

    data object CloseDialog : LibraryAction

    sealed interface Batch : LibraryAction

    data object OpenChangeCategory : Batch

    /**
     * The categories the dialog gave for the novels it moves, [novelIds]: those to add them to, then those to take them
     * out of. The novels travel with the action, since the dialog closes before it confirms.
     */
    data class SetCategories(val novelIds: List<Long>, val include: List<Long>, val exclude: List<Long>) :
        Batch

    data class MarkRead(val read: Boolean) : Batch

    data class DownloadSelection(val amount: DownloadAmount) : Batch

    data object RemoveSelection : Batch

    data class ConfirmRemoval(val removeFromLibrary: Boolean, val deleteDownloads: Boolean) : Batch

    data class NoticeEnded(val id: String) : LibraryAction

    /** Looks for the next unread chapter of [novelId], which the state then holds for the screen to open. */
    data class ContinueReading(val novelId: Long) : LibraryAction

    data object ChapterOpened : LibraryAction

    /** The random pick found no novel in the category shown. */
    data object NothingToPick : LibraryAction
}
