package com.novelrealm.mobile.feature.updates.selection

sealed interface UpdatesSelectionAction {
    data class MarkRead(val chapterIds: List<Long>, val read: Boolean) : UpdatesSelectionAction

    /** Bookmarks the chapters of [chapterIds], or takes their bookmark away; those already so are left out. */
    data class Bookmark(val chapterIds: List<Long>, val bookmark: Boolean) : UpdatesSelectionAction

    /** Queues the chapters of [chapterIds]; [retry] starts the queue again, one of them having failed. */
    data class Download(val chapterIds: List<Long>, val retry: Boolean) : UpdatesSelectionAction

    /** Deletes the downloads of the chapters of [chapterIds]. */
    data class Delete(val chapterIds: List<Long>) : UpdatesSelectionAction
}
