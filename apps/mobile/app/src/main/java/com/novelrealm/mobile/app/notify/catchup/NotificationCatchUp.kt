package com.novelrealm.mobile.app.notify.catchup

import com.novelrealm.client.model.NotificationResponse
import com.novelrealm.mobile.app.notify.display.PushMessage
import com.novelrealm.mobile.app.notify.display.pushMessageOf
import com.novelrealm.mobile.core.data.notification.CATCH_UP_PAGE_SIZE
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.dataOrNull

/** A bound on one run, should the server keep answering full pages: the next run goes on from where this one ended. */
private const val MAX_PAGES = 10

/**
 * Shows the unread notifications the pushes did not bring: when Firebase dropped messages it held too long, and on a
 * phone without Google Play services, where no push comes at all. The server answers after a seq the oldest first, a
 * page at a time; the seq kept moves to each notification once shown, never further, so that a run cut short loses
 * nothing. A first run of the session shows nothing and starts from the newest notification: the bell holds the past.
 */
class NotificationCatchUp(
    private val notifications: NotificationRepository,
    private val store: PushStore,
    private val session: SessionStore,
    private val show: (PushMessage) -> Unit,
) {

    /**
     * Reads from [after], the seq kept when Firebase reported dropped messages, since the pushes that came since moved
     * the kept one past them; from the kept seq otherwise. False when the server could not be reached, to try again.
     */
    suspend fun run(after: Long? = null): Boolean {
        val cursor = after ?: store.highestSeq.value

        if (!session.isAuthenticated.value) return true

        val caughtUp = if (cursor == null) startFromNow() else showAfter(cursor)
        notifications.refresh()

        return caughtUp
    }

    private suspend fun startFromNow(): Boolean {
        val latest = notifications.latestSeq().dataOrNull()

        latest?.let(store::recordSeq)

        return latest != null
    }

    private suspend fun showAfter(start: Long): Boolean {
        var cursor = start
        var pages = 0
        var page: List<NotificationResponse>?

        do {
            page = notifications.unreadAfter(cursor).dataOrNull()
            page?.forEach { notification ->
                if (!notification.actorDeleted) show(pushMessageOf(notification))
                store.recordSeq(notification.seq)
                cursor = maxOf(cursor, notification.seq)
            }

            pages += 1
        } while (page != null && page.size >= CATCH_UP_PAGE_SIZE && pages < MAX_PAGES)

        return page != null
    }
}
