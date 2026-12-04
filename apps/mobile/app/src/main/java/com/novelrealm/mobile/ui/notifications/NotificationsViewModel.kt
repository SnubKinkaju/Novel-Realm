package com.novelrealm.mobile.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import com.novelrealm.mobile.data.remote.http.ApiResult
import com.novelrealm.mobile.data.remote.http.dataOrNull
import com.novelrealm.mobile.data.remote.http.userMessage
import com.novelrealm.mobile.data.repository.discussion.NotificationRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val notifications: List<NotificationDto> = emptyList(),
    val unreadOnly: Boolean = false,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val unreadCount: Long = 0,
)

/**
 * The notifications received, page by page, with the unread filter. Opening one marks it read here first and on the
 * server next: the dot goes out under the finger, and a silent failure at worst lights it again on the next load.
 */
class NotificationsViewModel(private val notificationRepository: NotificationRepository) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    private var nextPage = 0

    /** The page request in flight, which a reload cancels so that the answer to an older filter never lands. */
    private var pageJob: Job? = null

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, isLoadingMore = false, error = null, endReached = false) }
        nextPage = 0
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            when (val page = notificationRepository.list(_state.value.unreadOnly, page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    _state.update {
                        it.copy(isLoading = false, notifications = page.data.content, endReached = page.data.isLastPage)
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = page.userMessage()) }
            }
            refreshUnreadCount()
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || current.endReached) return
        _state.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            when (val page = notificationRepository.list(current.unreadOnly, page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            notifications = (it.notifications + page.data.content).distinctBy { item -> item.id },
                            endReached = page.data.isLastPage,
                        )
                    }
                }
                is ApiResult.Error -> _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun setUnreadOnly(unreadOnly: Boolean) {
        if (_state.value.unreadOnly == unreadOnly) return
        _state.update { it.copy(unreadOnly = unreadOnly) }
        load()
    }

    fun markRead(notification: NotificationDto) {
        if (notification.read) return
        _state.update { state ->
            state.copy(
                notifications = state.notifications.map { if (it.id == notification.id) it.copy(read = true) else it },
                unreadCount = (state.unreadCount - 1).coerceAtLeast(0),
            )
        }
        viewModelScope.launch { notificationRepository.markRead(notification.id) }
    }

    fun markAllRead() {
        _state.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(read = true) }, unreadCount = 0)
        }
        viewModelScope.launch { notificationRepository.markAllRead() }
    }

    private suspend fun refreshUnreadCount() {
        val count = notificationRepository.unreadCount().dataOrNull() ?: return
        _state.update { it.copy(unreadCount = count) }
    }
}
