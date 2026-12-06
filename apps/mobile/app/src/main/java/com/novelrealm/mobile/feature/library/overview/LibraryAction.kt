package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.entry.LibraryCriteria
import com.novelrealm.mobile.feature.library.download.LibraryDownloadAction
import com.novelrealm.mobile.feature.library.download.LibraryDownloadUiState
import com.novelrealm.mobile.feature.library.selection.LibrarySelectionAction
import com.novelrealm.mobile.feature.library.shelves.LibraryTask

sealed interface LibraryAction {
    data object OpenRandom : LibraryAction
    data class Start(val unreadNotifications: Long) : LibraryAction
    data object Refresh : LibraryAction
    data class Browse(val criteria: LibraryCriteria) : LibraryAction
    data object LoadMore : LibraryAction
    data class VisibleCovers(val ids: Set<Long>) : LibraryAction
    data class SelectScope(val invert: Boolean) : LibraryAction
    data class Select(val novelId: Long, val range: Boolean = false) : LibraryAction
    data class ChooseNovels(val shelfId: Long) : LibraryAction
    data object EndSelection : LibraryAction
    data class MoveShelf(val shelfId: Long, val targetId: Long) : LibraryAction
    data class CreateShelf(val name: String) : LibraryAction
    data class RenameShelf(val shelfId: Long, val name: String) : LibraryAction
    data class DeleteShelf(val shelfId: Long, val confirmedOccupied: Boolean = false) : LibraryAction
    data class ChooseDestination(val preference: ShelfPreferenceResponse) : LibraryAction
    data class ChangeDisplay(val display: LibraryDisplay) : LibraryAction
    data class ApplyBatch(val action: LibrarySelectionAction) : LibraryAction
    data object DismissMessage : LibraryAction
    data class ResolveNotice(val id: String, val undo: Boolean) : LibraryAction
    data class OpenNovel(val novelId: Long) : LibraryAction
    data class OpenChapter(val novelId: Long, val chapterId: Long) : LibraryAction
    data object OpenExplore : LibraryAction
    data class OpenTask(val task: LibraryTask) : LibraryAction
    data class Downloads(val action: LibraryDownloadAction) : LibraryAction
    data class ShowDownloads(val downloads: LibraryDownloadUiState) : LibraryAction
}
