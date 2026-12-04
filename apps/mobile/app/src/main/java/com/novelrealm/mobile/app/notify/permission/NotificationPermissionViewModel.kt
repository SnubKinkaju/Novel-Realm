package com.novelrealm.mobile.app.notify.permission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Asks once per session: Android stops showing the request after two refusals, and a request at each start would
 * spend them. The end of the session forgets it, so that the next sign-in asks again.
 */
class NotificationPermissionViewModel(private val pushStore: PushStore) : ViewModel() {

    val uiState: StateFlow<NotificationPermissionUiState> = pushStore.permissionAsked
        .map(::NotificationPermissionUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NotificationPermissionUiState(pushStore.permissionAsked.value),
        )

    fun onAction(action: NotificationPermissionAction) {
        when (action) {
            NotificationPermissionAction.Asked -> pushStore.markPermissionAsked()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NotificationPermissionViewModel(appContainer().pushStore) }
        }
    }
}
