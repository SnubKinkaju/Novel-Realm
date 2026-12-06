package com.novelrealm.mobile.app.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.EventKind
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.preferences.OwnAvatar
import com.novelrealm.mobile.core.data.preferences.OwnAvatarStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The count of the bell badge, asked again when the screen that carries the bell comes back, and when a push arrives
 * while the app is open, rather than polled. A failure keeps the previous count: a stale number beats a badge that
 * blinks with the network. The avatar is the one the device kept for the signed-in account, never another account's.
 */
class ShellViewModel(
    private val notificationRepository: NotificationRepository,
    private val sessionStore: SessionStore,
    ownAvatarStore: OwnAvatarStore,
    private val messaging: MessagingLiveRepository,
) : ViewModel() {
    private val messageUnread = MutableStateFlow(0L)

    val uiState: StateFlow<ShellUiState> = combine(notificationRepository.unread, sessionStore.pseudo,
        ownAvatarStore.avatar, messageUnread, ::state)
        .stateIn(viewModelScope, SharingStarted.Eagerly, state(notificationRepository.unread.value,
            sessionStore.pseudo.value, ownAvatarStore.avatar.value, messageUnread.value))

    private var watch: Job? = null

    fun onAction(action: ShellAction) {
        when (action) {
            ShellAction.RefreshBell -> viewModelScope.launch {
                notificationRepository.unreadCount()
                refreshMessages()
            }
            ShellAction.Watch -> if (watch?.isActive != true) watch = viewModelScope.launch {
                messaging.events.filter { it.kind != EventKind.TYPING }.collect { refreshMessages() }
            }
            ShellAction.Unwatch -> watch?.cancel()
        }
    }

    /** The conversations with unread messages, for the envelope of the Fil and the dot of its tab. */
    private suspend fun refreshMessages() {
        messaging.unread().dataOrNull()?.let { messageUnread.value = it.unreadConversationCount }
    }

    private fun state(unread: Long, pseudo: String?, avatar: OwnAvatar, messages: Long): ShellUiState {
        val accountId = sessionStore.userId()
        val own = avatar.takeIf { accountId != null && it.accountId == accountId }

        return ShellUiState(unread, accountId, own?.pseudo ?: pseudo, own?.url, messages)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ShellViewModel(container.notificationRepository, container.sessionStore, container.ownAvatarStore,
                    container.messagingLiveRepository)
            }
        }
    }
}
