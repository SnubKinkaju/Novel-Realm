package com.novelrealm.mobile.feature.profile.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val UNREADABLE_IMAGE_MESSAGE = "Image illisible. Choisis un autre fichier."

/**
 * An image is sent as soon as it is picked, with no draft image to manage, while the pseudo and the bio wait for the
 * save.
 */
class EditProfileViewModel(
    private val userRepository: UserRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = mutableUiState.asStateFlow()

    fun onAction(action: EditProfileAction) {
        when (action) {
            EditProfileAction.Refresh -> refresh()
            is EditProfileAction.EditDraft -> mutableUiState.update { it.withDraft(action.draft) }
            EditProfileAction.Save -> save()
            is EditProfileAction.UploadImage -> uploadImage(action.kind, action.image)
            is EditProfileAction.DeleteImage -> changeImage(action.kind) { userRepository.deleteImage(action.kind) }
            // The screen handles it.
            EditProfileAction.Back -> Unit
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(error = null) }

            when (val account = userRepository.getMe()) {
                is ApiResult.Success -> {
                    // The settings saved on the account, from the web as well, prevail over those of the device.
                    preferencesStore.hydrateFromRemote(account.data.preferences)
                    mutableUiState.update { it.withAccount(account.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(error = account.userMessage()) }
            }
        }
    }

    private fun save() {
        if (mutableUiState.value.isSaving) return

        val draft = mutableUiState.value.draft
        mutableUiState.update { it.saving() }
        viewModelScope.launch {
            when (val result = userRepository.updateProfile(pseudo = draft.pseudo.trim(), bio = draft.bio)) {
                is ApiResult.Success -> mutableUiState.update { it.saved(result.data) }
                is ApiResult.Error -> mutableUiState.update { it.saveFailed(result.userMessage()) }
            }
        }
    }

    /** The size is checked before sending, to spare a round trip and give a precise message. */
    private fun uploadImage(kind: ImageKind, image: PickedImage) {
        if (mutableUiState.value.uploading != null) return

        val rejection = imageRejection(kind, image.bytes) ?: return changeImage(kind) {
            userRepository.uploadImage(kind, image.bytes, image.mimeType)
        }

        mutableUiState.update { it.copy(error = rejection) }
    }

    private fun changeImage(kind: ImageKind, request: suspend () -> ApiResult<UserResponse>) {
        if (mutableUiState.value.uploading != null) return

        mutableUiState.update { it.uploading(kind) }
        viewModelScope.launch {
            when (val result = request()) {
                is ApiResult.Success -> mutableUiState.update { it.imageChanged(result.data) }
                is ApiResult.Error -> mutableUiState.update { it.imageFailed(result.userMessage()) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { EditProfileViewModel(appContainer().userRepository, appContainer().preferencesStore) }
        }
    }
}

private fun imageRejection(kind: ImageKind, bytes: ByteArray): String? = when {
    bytes.isEmpty() -> UNREADABLE_IMAGE_MESSAGE
    bytes.size > kind.maxBytes -> "${kind.label} ne doit pas dépasser ${kind.maxMegabytes} Mo."
    else -> null
}

private val ImageKind.label: String
    get() = when (this) {
        ImageKind.AVATAR -> "La photo de profil"
        ImageKind.BANNER -> "La bannière"
    }
