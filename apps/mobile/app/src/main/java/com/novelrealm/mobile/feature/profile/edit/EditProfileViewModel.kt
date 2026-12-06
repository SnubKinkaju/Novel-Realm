package com.novelrealm.mobile.feature.profile.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val UNREADABLE_IMAGE_MESSAGE = "Image illisible. Choisissez un autre fichier."

/**
 * The pseudo, the bio and the pictures wait for the save, which sends them in turn and stops at the first failure:
 * what reached the server stays saved, the rest stays pending for the next try.
 */
class EditProfileViewModel(
    private val userRepository: UserRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = mutableUiState.asStateFlow()

    init {
        refresh()
    }

    fun onAction(action: EditProfileAction) {
        when (action) {
            EditProfileAction.Refresh -> refresh()
            is EditProfileAction.EditDraft -> mutableUiState.update { it.withDraft(action.draft) }
            EditProfileAction.Save -> save()
            is EditProfileAction.UploadImage -> pick(action.kind, action.image)
            is EditProfileAction.DeleteImage -> mutableUiState.update {
                if (it.isSaving) it else it.removed(action.kind)
            }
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
                    preferencesStore.hydrateAccount(account.data.id, account.data.preferences)
                    mutableUiState.update { it.withAccount(account.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(error = account.memberMessage()) }
            }
        }
    }

    private fun save() {
        val current = mutableUiState.value

        if (!current.valid || current.isSaving) return

        mutableUiState.update { it.saving() }
        viewModelScope.launch {
            if (saveDraft(current) && saveImages()) mutableUiState.update { it.saved() }
        }
    }

    private suspend fun saveDraft(current: EditProfileUiState): Boolean {
        val draft = current.draft

        if (current.user?.let(draft::differsFrom) != true) return true

        return when (val result = userRepository.updateProfile(pseudo = draft.pseudo.trim(), bio = draft.bio)) {
            is ApiResult.Success -> {
                mutableUiState.update { it.stored(result.data) }
                true
            }
            is ApiResult.Error -> {
                mutableUiState.update {
                    if (result.code == java.net.HttpURLConnection.HTTP_CONFLICT) {
                        it.copy(isSaving = false, pseudoError = result.memberMessage())
                    } else it.saveFailed(result.memberMessage())
                }

                false
            }
        }
    }

    private suspend fun saveImages(): Boolean {
        for ((kind, change) in mutableUiState.value.pending) {
            val image = change.image
            val result = if (image == null) userRepository.deleteImage(kind)
                else userRepository.uploadImage(kind, image.bytes, image.mimeType)

            when (result) {
                is ApiResult.Success -> mutableUiState.update { it.stored(result.data, kind) }
                is ApiResult.Error -> {
                    mutableUiState.update { it.saveFailed(result.memberMessage()) }

                    return false
                }
            }
        }

        return true
    }

    /** The size is checked when the image is picked, to give a precise message before anything is sent. */
    private fun pick(kind: ImageKind, image: PickedImage) {
        if (mutableUiState.value.isSaving) return

        val rejection = imageRejection(kind, image.bytes)
        mutableUiState.update { if (rejection == null) it.picked(kind, image) else it.copy(error = rejection) }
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
