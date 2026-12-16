package com.novelrealm.mobile.app.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.EventKind
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.libraryupdate.run.LibraryUpdateRepository
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.preferences.OwnAvatar
import com.novelrealm.mobile.core.data.preferences.OwnAvatarStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.syncschedule.AppForeground
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The count of the bell badge, asked once each time the app comes to the [foreground], and again when a push arrives
 * while the app is open or the inbox is refreshed, rather than polled or asked on a change of tab. A failure keeps the
 * previous count: a stale number beats a badge that blinks with the network. The avatar is the one the device kept for
 * the signed-in account, never another account's. [updates] starts the library update, and counts the new chapters it
 * found that the Updates page has not shown yet, Mihon's badge of its Updates tab.
 */
class ShellViewModel(
    private val notificationRepository: NotificationRepository,
    private val sessionStore: SessionStore,
    ownAvatarStore: OwnAvatarStore,
    private val messaging: MessagingLiveRepository,
    private val updates: LibraryUpdateRepository,
    foreground: AppForeground? = null,
) : ViewModel() {
    private val messageUnread = MutableStateFlow(0L)
    private val updateToast = MutableStateFlow<UpdateToast?>(null)

    val uiState: StateFlow<ShellUiState> = combine(notificationRepository.unread, sessionStore.pseudo,
        ownAvatarStore.avatar, messageUnread, ::state)
        .combine(updateToast) { state, toast -> state.copy(updateToast = toast) }
        .combine(updates.unseen) { state, unseen -> state.copy(newUpdates = unseen) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, state(notificationRepository.unread.value,
            sessionStore.pseudo.value, ownAvatarStore.avatar.value, messageUnread.value))

    private var watch: Job? = null
    private var toasts = 0L

    init {
        viewModelScope.launch { foreground?.entries?.collect { refreshBell() } }
    }

    fun onAction(action: ShellAction) {
        when (action) {
            ShellAction.RefreshBell -> viewModelScope.launch { refreshBell() }
            ShellAction.Watch -> if (watch?.isActive != true) watch = viewModelScope.launch {
                messaging.events.filter { it.kind != EventKind.TYPING }.collect { refreshMessages() }
            }
            ShellAction.Unwatch -> watch?.cancel()
            is ShellAction.UpdateLibrary -> viewModelScope.launch {
                val started = updates.start(action.categoryId)

                // Mihon's toasts: started, of a category or not, or already running
                updateToast.value = UpdateToast(++toasts, when {
                    !started -> R.string.library_update_running_message
                    action.categoryId != null -> R.string.library_updating_shelf_message
                    else -> R.string.library_updating_library_message
                })
            }
            is ShellAction.ToastShown -> updateToast.update { it?.takeUnless { toast -> toast.id == action.id } }
        }
    }

    private suspend fun refreshBell() {
        notificationRepository.unreadCount()
        refreshMessages()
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
                val updates = LibraryUpdateRepository(container.libraryUpdates.startLibraryUpdate,
                    container.libraryPreferences)

                ShellViewModel(container.notificationRepository, container.sessionStore, container.ownAvatarStore,
                    container.messagingLiveRepository, updates, container.foreground)
            }
        }
    }
}
