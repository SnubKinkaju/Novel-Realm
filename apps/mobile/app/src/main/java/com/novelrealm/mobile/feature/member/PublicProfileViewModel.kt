package com.novelrealm.mobile.feature.member

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.account.UserRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PublicProfileViewModel(
    private val userId: Long,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(PublicProfileUiState())
    val uiState: StateFlow<PublicProfileUiState> = mutableUiState.asStateFlow()

    init {
        load()
    }

    fun onAction(action: PublicProfileAction) {
        when (action) {
            PublicProfileAction.Retry -> load()
            // The screen handles it.
            PublicProfileAction.Back -> Unit
        }
    }

    private fun load() {
        mutableUiState.update { it.loading() }
        viewModelScope.launch {
            when (val result = userRepository.getPublicProfile(userId)) {
                is ApiResult.Success -> mutableUiState.update { it.loaded(result.data) }
                is ApiResult.Error -> mutableUiState.update { it.failed(result.userMessage()) }
            }
        }
    }

    companion object {
        fun factory(userId: Long) = viewModelFactory {
            initializer { PublicProfileViewModel(userId, appContainer().userRepository) }
        }
    }
}
