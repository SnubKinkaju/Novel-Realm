package com.novelrealm.mobile.feature.settings.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MessagingSettingsRequest
import com.novelrealm.mobile.core.data.messages.MessagingSettingsRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import com.novelrealm.mobile.di.appContainer
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The server's value for an account that never changed it, shown disabled until the account answers. */
internal const val PUSH_PREVIEWS_BY_DEFAULT = true

internal data class NotificationSettingsUiState(val previews: Boolean? = null, val busy: Boolean = false,
    val error: ApiResult.Error? = null, val hideLibraryTitles: Boolean = false)

internal sealed interface NotificationSettingsAction {
    data object Refresh : NotificationSettingsAction
    data class Preview(val show: Boolean) : NotificationSettingsAction
    data class HideLibraryTitles(val hide: Boolean) : NotificationSettingsAction
}

internal class NotificationSettingsViewModel(
    private val messages: MessagingSettingsRepository,
    library: LibraryPreferences,
) : ViewModel() {
    private val state = MutableStateFlow(NotificationSettingsUiState())
    private val hideTitles = library.hideLibraryNotificationTitles

    val uiState: StateFlow<NotificationSettingsUiState> = combine(state, hideTitles.changes()) { current, hidden ->
        current.copy(hideLibraryTitles = hidden)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds),
        NotificationSettingsUiState(hideLibraryTitles = hideTitles.get()))

    fun onAction(action: NotificationSettingsAction) {
        when (action) {
            is NotificationSettingsAction.HideLibraryTitles -> hideTitles.set(action.hide)
            NotificationSettingsAction.Refresh -> requestPreviews()
            is NotificationSettingsAction.Preview -> requestPreviews(action.show)
        }
    }

    private fun requestPreviews(show: Boolean? = null) {
        if (state.value.busy) return

        state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = if (show == null) messages.get()
            else messages.update(MessagingSettingsRequest(pushPreviews = show))

            when (result) {
                is ApiResult.Error -> state.update { it.copy(busy = false, error = result) }
                is ApiResult.Success -> state.value = NotificationSettingsUiState(previews = result.data.pushPreviews)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()

                NotificationSettingsViewModel(container.messagingSettingsRepository, container.libraryPreferences)
            }
        }
    }
}
