package com.novelrealm.mobile.core.data.notification

import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.WriteFate
import com.novelrealm.mobile.core.network.writeFate
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Marks read on the server the notification a push opened, for the account it was opened under: a failure for now, by
 * [writeFate], is sent again later through [retry]; signed out, the mark waits for the session; under another account,
 * it is dropped.
 */
class OpenedPushRepository(
    private val notifications: NotificationRepository,
    private val session: SessionStore,
    private val retry: (Long, Long?) -> Unit,
) {
    suspend fun open(id: Long) = withContext(NonCancellable) {
        val account = session.userId()

        if (!acknowledge(id, account)) retry(id, account)
    }

    /**
     * True once nothing is left to send: the server took the mark or refused it, or another account signed in. A mark
     * of no known account, a session older than the ids, is not kept through a sign-out.
     */
    suspend fun acknowledge(id: Long, account: Long?): Boolean = when {
        !session.isAuthenticated.value -> account == null
        session.userId() != account -> true
        else -> notifications.markRead(id).writeFate != WriteFate.Later
    }
}
