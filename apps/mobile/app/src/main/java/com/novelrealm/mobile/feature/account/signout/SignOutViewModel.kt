package com.novelrealm.mobile.feature.account.signout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.syncstatus.SyncStatusRepository
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The sign-out of plan 2.12: the changes waiting go first, within 5 s. When some remain, the member is told how many,
 * and tries again or signs out anyway; the account's file stays on the phone, so they go at the next sign-in. Removing
 * this phone's data always shows the count first, then deletes the file once the sign-out closed it.
 */
class SignOutViewModel(private val statusRepository: SyncStatusRepository) : ViewModel() {

    private val mutableUiState = MutableStateFlow(SignOutUiState())
    val uiState: StateFlow<SignOutUiState> = mutableUiState.asStateFlow()

    fun onAction(action: SignOutAction) {
        when (action) {
            is SignOutAction.Start -> start(action.removeData)
            SignOutAction.Confirm -> confirm()
            SignOutAction.Retry -> start(mutableUiState.value.removeData)
            SignOutAction.Dismiss -> mutableUiState.update { SignOutUiState() }
        }
    }

    private fun start(removeData: Boolean) {
        if (mutableUiState.value.flushing) return

        mutableUiState.update { SignOutUiState(flushing = true, removeData = removeData) }
        viewModelScope.launch {
            val pending = statusRepository.flushBeforeSignOut()
            val asking = removeData || pending > 0

            mutableUiState.update {
                it.copy(flushing = false, asking = asking, pending = pending, done = !asking)
            }
        }
    }

    private fun confirm() {
        val state = mutableUiState.value

        viewModelScope.launch {
            if (state.removeData) statusRepository.removeOnSignOut()

            mutableUiState.update { it.copy(asking = false, done = true) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SignOutViewModel(appContainer().sync.status) }
        }
    }
}
