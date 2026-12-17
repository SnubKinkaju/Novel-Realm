package com.novelrealm.mobile.feature.library.overview

/** What the library's screen asks of its view model: Mihon's public functions of `LibraryViewModel`, one case each. */
sealed interface LibraryAction {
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

    data object OpenChangeCategory : LibraryAction

    data object CloseDialog : LibraryAction

    /**
     * The categories the dialog gave for the novels it moves, [novelIds]: those to add them to, then those to take them
     * out of. The novels travel with the action, since the dialog closes before it confirms.
     */
    data class SetCategories(val novelIds: List<Long>, val include: List<Long>, val exclude: List<Long>) :
        LibraryAction

    data class MarkRead(val read: Boolean) : LibraryAction

    /** Takes the selection out of the library at once; its notice offers Undo. */
    data object RemoveSelection : LibraryAction

    data class NoticeEnded(val id: String, val performed: Boolean) : LibraryAction

    /** Looks for the next unread chapter of [novelId], which the state then holds for the screen to open. */
    data class ContinueReading(val novelId: Long) : LibraryAction

    data object ChapterOpened : LibraryAction

    /** The random pick found no novel in the category shown. */
    data object NothingToPick : LibraryAction
}
