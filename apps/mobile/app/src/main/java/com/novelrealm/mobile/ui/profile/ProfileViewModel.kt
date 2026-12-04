package com.novelrealm.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.local.AppPreferences
import com.novelrealm.mobile.data.local.PreferencesStore
import com.novelrealm.mobile.data.remote.dto.account.UserDto
import com.novelrealm.mobile.data.remote.dto.account.UserStatsDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.ImageKind
import com.novelrealm.mobile.data.repository.account.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal const val PSEUDO_MIN_LENGTH = 3
internal const val PSEUDO_MAX_LENGTH = 30
internal const val PSEUDO_INPUT_LIMIT = 40
internal const val BIO_MAX_LENGTH = 280

private const val UNREADABLE_IMAGE_MESSAGE = "Image illisible. Choisis un autre fichier."

/** An empty bio erases it on the server. */
data class ProfileDraft(val pseudo: String = "", val bio: String = "") {

    val pseudoLength: Int get() = pseudo.trim().length

    val pseudoError: String?
        get() = when {
            pseudoLength < PSEUDO_MIN_LENGTH -> "Au moins $PSEUDO_MIN_LENGTH caractères"
            pseudoLength > PSEUDO_MAX_LENGTH -> "$PSEUDO_MAX_LENGTH caractères maximum"
            else -> null
        }

    fun differsFrom(user: UserDto): Boolean = pseudo.trim() != user.pseudo || bio.trim() != user.bio.orEmpty().trim()
}

data class ProfileUiState(
    val error: String? = null,
    val user: UserDto? = null,
    val stats: UserStatsDto? = null,
    val draft: ProfileDraft = ProfileDraft(),
    val isSaving: Boolean = false,
    val uploading: ImageKind? = null,
    val savedSuccessfully: Boolean = false,
) {

    val isLoading: Boolean get() = user == null && error == null

    val canSave: Boolean
        get() = user != null && draft.pseudoError == null && draft.differsFrom(user) && !isSaving
}

/** The hub and the edit screen each hold their own instance and refresh it when shown, so that both show fresh data. */
class ProfileViewModel(
    private val userRepository: UserRepository,
    private val preferencesStore: PreferencesStore,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = mutableState.asStateFlow()

    val preferences: StateFlow<AppPreferences> = preferencesStore.state

    fun refresh() {
        viewModelScope.launch {
            mutableState.update { it.copy(error = null) }
            val statsRequest = async { userRepository.getMyStats() }

            when (val account = userRepository.getMe()) {
                is ApiResult.Success -> {
                    // The settings saved on the account, from the web as well, prevail over those of the device.
                    preferencesStore.hydrateFromRemote(account.data.preferences)
                    val stats = statsRequest.await().dataOrNull()
                    mutableState.update { it.withAccount(account.data, stats) }
                }
                is ApiResult.Error -> mutableState.update { it.copy(error = account.userMessage()) }
            }
        }
    }

    /** Typing past the input limit is ignored, as a text field with a maximum length would. */
    fun editDraft(draft: ProfileDraft) {
        if (draft.pseudo.length > PSEUDO_INPUT_LIMIT || draft.bio.length > BIO_MAX_LENGTH) return

        mutableState.update { it.copy(draft = draft) }
    }

    fun saveProfile() {
        if (mutableState.value.isSaving) return

        val draft = mutableState.value.draft
        mutableState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            when (val result = userRepository.updateProfile(pseudo = draft.pseudo.trim(), bio = draft.bio)) {
                is ApiResult.Success -> mutableState.update {
                    it.copy(isSaving = false, user = result.data, savedSuccessfully = true)
                }
                is ApiResult.Error -> mutableState.update { it.copy(isSaving = false, error = result.userMessage()) }
            }
        }
    }

    /**
     * The screen reads the bytes, having the `Context` this ViewModel must never hold. The size is checked before
     * sending, to spare a round trip and give a precise message; the server checks the size and the real format again.
     */
    fun uploadImage(kind: ImageKind, bytes: ByteArray, mimeType: String?) {
        if (mutableState.value.uploading != null) return

        val rejection = imageRejection(kind, bytes) ?: return changeImage(kind) {
            userRepository.uploadImage(kind, bytes, mimeType)
        }
        mutableState.update { it.copy(error = rejection) }
    }

    fun deleteImage(kind: ImageKind) = changeImage(kind) { userRepository.deleteImage(kind) }

    private fun changeImage(kind: ImageKind, request: suspend () -> ApiResult<UserDto>) {
        if (mutableState.value.uploading != null) return

        mutableState.update { it.copy(uploading = kind, error = null) }
        viewModelScope.launch {
            when (val result = request()) {
                is ApiResult.Success -> mutableState.update { it.copy(uploading = null, user = result.data) }
                is ApiResult.Error -> mutableState.update { it.copy(uploading = null, error = result.userMessage()) }
            }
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

/** The draft is seeded once per account: a refresh of the same account keeps what the user is typing. */
private fun ProfileUiState.withAccount(account: UserDto, stats: UserStatsDto?): ProfileUiState {
    val seededDraft = if (user?.id == account.id) draft else ProfileDraft(account.pseudo, account.bio.orEmpty())

    return copy(user = account, stats = stats, draft = seededDraft)
}
