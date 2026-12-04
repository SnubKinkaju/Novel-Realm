package com.novelrealm.mobile.feature.novel.library

sealed interface NovelLibraryAction {

    data class SelectStatus(val status: String) : NovelLibraryAction

    data class ApplyShelves(val selectedIds: Set<Long>) : NovelLibraryAction

    data class CreateShelf(val name: String) : NovelLibraryAction

    data object RemoveFromLibrary : NovelLibraryAction
}
