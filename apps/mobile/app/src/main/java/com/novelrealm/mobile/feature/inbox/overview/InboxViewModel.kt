package com.novelrealm.mobile.feature.inbox.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.network.userMessage
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The notifications received, page by page, with the unread filter. Opening one marks it read here first and on the
 * server next: the dot goes out under the finger, and a silent failure at worst lights it again on the next load.
 */
class InboxViewModel(private val notificationRepository: NotificationRepository) : ViewModel() {

    private val mutableUiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = mutableUiState.asStateFlow()

    private var nextPage = 0

    /** The page request in flight, which a reload cancels so that the answer to an older filter never lands. */
    private var pageJob: Job? = null

    init {
        load()
    }

    fun onAction(action: InboxAction) {
        when (action) {
            InboxAction.Retry -> load()
            InboxAction.LoadMore -> loadMore()
            is InboxAction.ShowUnreadOnly -> showUnreadOnly(action.unreadOnly)
            InboxAction.MarkAllRead -> markAllRead()
            is InboxAction.OpenNotification -> markRead(action.notification)
            InboxAction.Back, is InboxAction.OpenChapter -> Unit
        }
    }

    private fun load() {
        mutableUiState.update { it.reloading() }
        nextPage = 0
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            when (val page = notificationRepository.list(mutableUiState.value.unreadOnly, page = 0)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    mutableUiState.update { it.firstPageLoaded(page.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoading = false, error = page.userMessage()) }
            }

            refreshUnreadCount()
        }
    }

    private fun loadMore() {
        val current = mutableUiState.value

        if (!current.canLoadMore) return
        mutableUiState.update { it.copy(isLoadingMore = true) }
        pageJob = viewModelScope.launch {
            when (val page = notificationRepository.list(current.unreadOnly, page = nextPage)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    mutableUiState.update { it.nextPageLoaded(page.data) }
                }
                is ApiResult.Error -> mutableUiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun showUnreadOnly(unreadOnly: Boolean) {
        if (mutableUiState.value.unreadOnly == unreadOnly) return
        mutableUiState.update { it.copy(unreadOnly = unreadOnly) }
        load()
    }

    private fun markRead(notification: NotificationResponse) {
        if (notification.read) return
        mutableUiState.update { it.read(notification.id) }
        viewModelScope.launch { notificationRepository.markRead(notification.id) }
    }

    private fun markAllRead() {
        mutableUiState.update { it.allRead() }
        viewModelScope.launch { notificationRepository.markAllRead() }
    }

    private suspend fun refreshUnreadCount() {
        val count = notificationRepository.unreadCount().dataOrNull() ?: return
        mutableUiState.update { it.copy(unreadCount = count) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { InboxViewModel(appContainer().notificationRepository) }
        }
    }
}
