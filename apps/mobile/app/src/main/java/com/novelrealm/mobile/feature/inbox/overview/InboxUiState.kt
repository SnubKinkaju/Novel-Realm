package com.novelrealm.mobile.feature.inbox.overview

import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.HttpMessagePolicy
import com.novelrealm.mobile.core.ui.error.toUiText
import java.util.UUID

data class InboxUiState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val offline: Boolean = false,
    val notifications: List<SocialNoticeResponse> = emptyList(),
    val unreadOnly: Boolean = false,
    val isLoadingMore: Boolean = false,
    val nextCursor: String? = null,
    val unreadCount: Long = 0,
    val reading: Map<String, Boolean> = emptyMap(),
    val covers: Map<Long, String> = emptyMap(),
    val readingAll: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
    val pageError: UiText? = null,
    val answering: Set<String> = emptySet(),
    val viewerId: Long? = null,
) {
    val visibleCount get() = if (readingAll) 0L else
        (unreadCount + notifications.sumOf { difference(it, reading[it.id]) }).coerceAtLeast(0)

    val visibleNotifications get() = notifications.map { row ->
        row.copy(read = readingAll || (reading[row.id] ?: row.read))
    }.filter { !unreadOnly || !it.read }
}

internal fun InboxUiState.withMessage(text: UiText) = copy(notices = notices + NrNotice(UUID.randomUUID().toString(),
    text))

private fun difference(row: SocialNoticeResponse, read: Boolean?): Long = when {
    read == null || read == row.read -> 0L
    read -> -1L
    else -> 1L
}

internal fun InboxUiState.afterRead(id: String?, read: Boolean, result: ApiResult<Unit>): InboxUiState {
    val finished = if (id == null) copy(readingAll = false) else copy(reading = reading - id)

    if (result is ApiResult.Error) return finished.withMessage(result.toUiText(HttpMessagePolicy.Sanitized))

    val delta = notifications.firstOrNull { it.id == id }?.let { difference(it, read) } ?: 0L

    return finished.copy(unreadCount = if (id == null) 0L else (unreadCount + delta).coerceAtLeast(0),
        notifications = notifications.map { if (id == null || it.id == id) it.copy(read = read) else it })
}
