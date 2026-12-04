package com.novelrealm.mobile.feature.profile.edit

import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.ImageKind

internal const val PSEUDO_MIN_LENGTH = 3
internal const val PSEUDO_MAX_LENGTH = 30
internal const val PSEUDO_INPUT_LIMIT = 40
internal const val BIO_MAX_LENGTH = 280

/** An empty bio erases it on the server. */
data class ProfileDraft(val pseudo: String = "", val bio: String = "") {

    val pseudoLength: Int get() = pseudo.trim().length

    val pseudoError: String?
        get() = when {
            pseudoLength < PSEUDO_MIN_LENGTH -> "Au moins $PSEUDO_MIN_LENGTH caractères"
            pseudoLength > PSEUDO_MAX_LENGTH -> "$PSEUDO_MAX_LENGTH caractères maximum"
            else -> null
        }

    fun differsFrom(user: UserResponse): Boolean =
        pseudo.trim() != user.pseudo || bio.trim() != user.bio.orEmpty().trim()
}

/** [uploading] is the image being sent; one at a time. [error] says why the last load, save or image failed. */
data class EditProfileUiState(
    val user: UserResponse? = null,
    val draft: ProfileDraft = ProfileDraft(),
    val isSaving: Boolean = false,
    val uploading: ImageKind? = null,
    val savedSuccessfully: Boolean = false,
    val error: String? = null,
) {

    val canSave: Boolean
        get() = user != null && draft.pseudoError == null && draft.differsFrom(user) && !isSaving
}

/** The draft is seeded once per account: a refresh of the same account keeps what the user is typing. */
internal fun EditProfileUiState.withAccount(account: UserResponse): EditProfileUiState {
    val seededDraft = if (user?.id == account.id) draft else ProfileDraft(account.pseudo, account.bio.orEmpty())

    return copy(user = account, draft = seededDraft)
}

/** Typing past the input limit is ignored, as a text field with a maximum length would. */
internal fun EditProfileUiState.withDraft(edited: ProfileDraft): EditProfileUiState =
    if (edited.pseudo.length > PSEUDO_INPUT_LIMIT || edited.bio.length > BIO_MAX_LENGTH) this else copy(draft = edited)

internal fun EditProfileUiState.saving(): EditProfileUiState = copy(isSaving = true, error = null)

internal fun EditProfileUiState.saved(account: UserResponse): EditProfileUiState =
    copy(isSaving = false, user = account, savedSuccessfully = true)

internal fun EditProfileUiState.saveFailed(message: String): EditProfileUiState =
    copy(isSaving = false, error = message)

internal fun EditProfileUiState.uploading(kind: ImageKind): EditProfileUiState = copy(uploading = kind, error = null)

internal fun EditProfileUiState.imageChanged(account: UserResponse): EditProfileUiState =
    copy(uploading = null, user = account)

internal fun EditProfileUiState.imageFailed(message: String): EditProfileUiState =
    copy(uploading = null, error = message)
