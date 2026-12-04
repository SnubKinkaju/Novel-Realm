package com.novelrealm.mobile.feature.profile.edit

import com.novelrealm.mobile.core.data.account.ImageKind

/**
 * An image the user picked, read by the screen, which has the `Context` the ViewModel must never hold. An unreadable
 * image has no bytes: the ViewModel rejects it with the message the user sees.
 */
class PickedImage(val bytes: ByteArray, val mimeType: String?)

sealed interface EditProfileAction {

    data object Refresh : EditProfileAction

    data class EditDraft(val draft: ProfileDraft) : EditProfileAction

    data object Save : EditProfileAction

    data class UploadImage(val kind: ImageKind, val image: PickedImage) : EditProfileAction

    data class DeleteImage(val kind: ImageKind) : EditProfileAction

    data object Back : EditProfileAction
}
