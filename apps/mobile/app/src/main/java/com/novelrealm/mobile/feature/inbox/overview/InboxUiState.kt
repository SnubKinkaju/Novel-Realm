package com.novelrealm.mobile.feature.inbox.overview

import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.client.model.PageResponseNotificationResponse

/** The notifications received, and the unread count the tab shows. */
data class InboxUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val notifications: List<NotificationResponse> = emptyList(),
    val unreadOnly: Boolean = false,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val unreadCount: Long = 0,
)

internal val InboxUiState.canLoadMore: Boolean get() = !isLoading && !isLoadingMore && !endReached

internal fun InboxUiState.reloading(): InboxUiState =
    copy(isLoading = true, isLoadingMore = false, error = null, endReached = false)

internal fun InboxUiState.firstPageLoaded(page: PageResponseNotificationResponse): InboxUiState =
    copy(isLoading = false, notifications = page.content, endReached = page.isLastPage)

internal fun InboxUiState.nextPageLoaded(page: PageResponseNotificationResponse): InboxUiState =
    copy(
        isLoadingMore = false,
        notifications = (notifications + page.content).distinctBy { it.id },
        endReached = page.isLastPage,
    )

internal fun InboxUiState.read(notificationId: Long): InboxUiState =
    copy(
        notifications = notifications.map { if (it.id == notificationId) it.copy(read = true) else it },
        unreadCount = (unreadCount - 1).coerceAtLeast(0),
    )

internal fun InboxUiState.allRead(): InboxUiState =
    copy(notifications = notifications.map { it.copy(read = true) }, unreadCount = 0)

private val PageResponseNotificationResponse.isLastPage: Boolean get() = page >= totalPages - 1
