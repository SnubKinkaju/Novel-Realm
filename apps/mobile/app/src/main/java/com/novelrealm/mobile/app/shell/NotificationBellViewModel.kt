package com.novelrealm.mobile.app.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The count of the bell badge, asked again when the screen that carries the bell comes back rather than polled. A
 * failure keeps the previous count: a stale number beats a badge that blinks with the network.
 */
class NotificationBellViewModel(private val notificationRepository: NotificationRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationBellUiState())
    val uiState: StateFlow<NotificationBellUiState> = _uiState.asStateFlow()

    fun onAction(action: NotificationBellAction) {
        when (action) {
            NotificationBellAction.Refresh -> refresh()
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            notificationRepository.unreadCount().dataOrNull()?.let { count ->
                _uiState.update { it.copy(unreadCount = count) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NotificationBellViewModel(appContainer().notificationRepository) }
        }
    }
}
