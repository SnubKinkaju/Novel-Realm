package com.novelrealm.mobile.feature.profile.edit

import com.novelrealm.mobile.core.data.account.ImageKind

/**
 * An image the user picked and cropped, made by the screen, which has the `Context` the ViewModel must never hold. An
 * unreadable image has no bytes: the ViewModel rejects it with the message the user sees. [preview] is its local
 * address, shown in the header until the save sends it, and [original] the picture it was cropped from.
 */
class PickedImage(val bytes: ByteArray, val mimeType: String?, val preview: String? = null,
    val original: String? = null)

sealed interface EditProfileAction {

    data object Refresh : EditProfileAction

    data class EditDraft(val draft: ProfileDraft) : EditProfileAction

    data object Save : EditProfileAction

    data class UploadImage(val kind: ImageKind, val image: PickedImage) : EditProfileAction

    data class DeleteImage(val kind: ImageKind) : EditProfileAction

    data object Back : EditProfileAction
}
