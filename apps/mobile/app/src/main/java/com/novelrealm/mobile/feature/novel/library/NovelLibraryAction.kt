package com.novelrealm.mobile.feature.novel.library

sealed interface NovelLibraryAction {
    data object Add : NovelLibraryAction
    data object Manage : NovelLibraryAction
    data object ClearError : NovelLibraryAction
    data object Dismiss : NovelLibraryAction
    data class SelectStatus(val status: String) : NovelLibraryAction
    data class ApplyShelves(val selectedIds: Set<Long>, val names: List<String> = emptyList()) : NovelLibraryAction
    data class FinishNotice(val id: String, val undo: Boolean) : NovelLibraryAction
    data object RemoveFromLibrary : NovelLibraryAction
}
