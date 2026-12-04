package com.novelrealm.mobile.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.repository.discussion.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The count of the bell badge, asked again when the screen that carries the bell comes back rather than polled. A
 * failure keeps the previous count: a stale number beats a badge that blinks with the network.
 */
class NotificationBellViewModel(private val notificationRepository: NotificationRepository) : ViewModel() {

    private val _unreadCount = MutableStateFlow(0L)
    val unreadCount: StateFlow<Long> = _unreadCount.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            notificationRepository.unreadCount().dataOrNull()?.let { _unreadCount.value = it }
        }
    }
}
