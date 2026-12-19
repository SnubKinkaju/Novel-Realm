package com.novelrealm.mobile.app.notify.catchup

import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.network.dataOrNull

private const val IDS_PER_REQUEST = 100

/** Reconciles a snapshot of posted IDs, so a notification arriving during a request stays in the shade. */
class NotificationShade(
    private val notifications: NotificationRepository,
    private val posted: () -> List<Long>,
    private val dismiss: (Set<Long>) -> Unit,
    private val reconcileDirect: suspend () -> Boolean = { true },
) {
    suspend fun reconcile(): Boolean {
        val read = mutableSetOf<Long>()

        for (ids in posted().chunked(IDS_PER_REQUEST)) {
            val unread = notifications.unreadIds(ids).dataOrNull() ?: return false
            read.addAll(ids - unread.toSet())
        }

        dismiss(read)

        return reconcileDirect()
    }
}
