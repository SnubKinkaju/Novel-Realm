package com.novelrealm.mobile.core.data.notification

import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection.HTTP_CLIENT_TIMEOUT
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR

private const val TOO_MANY_REQUESTS = 429

class OpenedPushRepository(
    private val notifications: NotificationRepository,
    private val session: SessionStore,
    private val retry: (Long, Long?) -> Unit,
) {
    suspend fun open(id: Long) = withContext(NonCancellable) {
        val account = session.userId()

        if (!acknowledge(id, account)) retry(id, account)
    }

    suspend fun acknowledge(id: Long, account: Long?): Boolean {
        if (!session.isAuthenticated.value || session.userId() != account) return true

        return !notifications.markRead(id).shouldRetry()
    }
}

private fun ApiResult<Unit>.shouldRetry(): Boolean {
    if (this !is ApiResult.Error) return false

    return code == null || code >= HTTP_INTERNAL_ERROR || code == HTTP_CLIENT_TIMEOUT || code == TOO_MANY_REQUESTS
}
