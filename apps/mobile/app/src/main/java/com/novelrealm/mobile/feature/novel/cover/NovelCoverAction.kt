package com.novelrealm.mobile.feature.novel.cover

import android.net.Uri

/**
 * What the cover sheet asks: to share the cover, to save it ([document] on Android 8 and 9), to take [image] as its
 * custom cover or take the custom cover away, to say a novel must be in the library first, or a notice done.
 */
sealed interface NovelCoverAction {
    data object Share : NovelCoverAction
    data class Save(val document: Uri?) : NovelCoverAction
    data class Edit(val image: Uri) : NovelCoverAction
    data object DeleteCustomCover : NovelCoverAction
    data object AddToLibraryFirst : NovelCoverAction
    data class ShareResult(val opened: Boolean) : NovelCoverAction
    data class NoticeDone(val id: String) : NovelCoverAction
}

/** Mihon's EditCoverAction, named apart from the actions of the screen: what the edit button of the sheet does. */
enum class EditCoverOption {
    EDIT,
    DELETE,
    ADD_TO_LIBRARY,
}
