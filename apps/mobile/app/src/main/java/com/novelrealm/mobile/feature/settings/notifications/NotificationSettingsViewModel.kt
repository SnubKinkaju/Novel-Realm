package com.novelrealm.mobile.feature.settings.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.mobile.core.data.messages.MessagingSettingsRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The server's value for an account that never changed it, shown disabled until the account answers. */
internal const val PUSH_PREVIEWS_BY_DEFAULT = true

internal data class NotificationSettingsUiState(val previews: Boolean? = null, val busy: Boolean = false,
    val error: ApiResult.Error? = null)

internal sealed interface NotificationSettingsAction {
    data object Refresh : NotificationSettingsAction
    data class Preview(val show: Boolean) : NotificationSettingsAction
}

internal class NotificationSettingsViewModel(private val messages: MessagingSettingsRepository) : ViewModel() {
    private val state = MutableStateFlow(NotificationSettingsUiState())
    val uiState: StateFlow<NotificationSettingsUiState> = state.asStateFlow()

    fun onAction(action: NotificationSettingsAction) {
        if (state.value.busy) return

        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = when (action) {
                NotificationSettingsAction.Refresh -> messages.get()
                is NotificationSettingsAction.Preview ->
                    messages.update(MessagingSettingsRequest(pushPreviews = action.show))
            }

            when (result) {
                is ApiResult.Error -> state.update { it.copy(busy = false, error = result) }
                is ApiResult.Success -> state.value = NotificationSettingsUiState(previews = result.data.pushPreviews)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NotificationSettingsViewModel(appContainer().messagingSettingsRepository) }
        }
    }
}
