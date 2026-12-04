package com.novelrealm.mobile.feature.library.overview

sealed interface LibraryAction {

    data object Refresh : LibraryAction

    /** [status] is a ReadingStatus id; null shows every status. */
    data class FilterByStatus(val status: String?) : LibraryAction

    data class OpenNovel(val novelId: Long) : LibraryAction

    data object OpenNotifications : LibraryAction

    data class ToggleShelf(val novelId: Long, val shelfId: Long) : LibraryAction

    data class MarkAllRead(val novelId: Long) : LibraryAction

    data class RemoveFromLibrary(val novelId: Long) : LibraryAction

    data class CreateShelf(val name: String) : LibraryAction

    /** Creates a shelf and files the novel of the quick actions in it. */
    data class CreateShelfFor(val novelId: Long, val name: String) : LibraryAction

    data class RenameShelf(val shelfId: Long, val name: String) : LibraryAction

    data class DeleteShelf(val shelfId: Long) : LibraryAction
}
