package com.novelrealm.mobile.app.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The count of the bell badge, asked again when the screen that carries the bell comes back, and when a push arrives
 * while the app is open, rather than polled. A failure keeps the previous count: a stale number beats a badge that
 * blinks with the network.
 */
class NotificationBellViewModel(
    private val notificationRepository: NotificationRepository,
    pushStore: PushStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationBellUiState())
    val uiState: StateFlow<NotificationBellUiState> = _uiState.asStateFlow()

    init {
        // Each push that arrives raises the seq the store keeps: the count is asked then, the first value aside.
        pushStore.highestSeq.drop(1).onEach { refresh() }.launchIn(viewModelScope)
    }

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
            initializer {
                val container = appContainer()
                NotificationBellViewModel(container.notificationRepository, container.pushStore)
            }
        }
    }
}
