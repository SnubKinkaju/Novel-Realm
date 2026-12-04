package com.novelrealm.mobile.ui.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.account.PublicUserDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.account.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PublicProfileUiState(
    val isLoading: Boolean = true,
    val user: PublicUserDto? = null,
    val error: String? = null,
)

class PublicProfileViewModel(
    private val userId: Long,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(PublicProfileUiState())
    val state: StateFlow<PublicProfileUiState> = mutableState.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutableState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            when (val result = userRepository.getPublicProfile(userId)) {
                is ApiResult.Success -> mutableState.update { it.copy(isLoading = false, user = result.data) }
                is ApiResult.Error -> mutableState.update { it.copy(isLoading = false, error = result.userMessage()) }
            }
        }
    }
}
