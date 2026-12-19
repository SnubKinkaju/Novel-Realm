package com.novelrealm.mobile.app.notify.direct

import com.novelrealm.client.model.DirectAlertResponse
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isTransient
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One current snapshot serves both dropped pushes and changes to posted conversations. Finish every page before
 * removing anything. A delayed push cannot reinsert its old preview, and a swipe stays effective until a new message.
 */
internal class DirectAlertSync(
    private val session: SessionStore,
    private val conversations: () -> ConversationRepository,
    private val store: PushStore,
    private val notifier: DirectMessageNotifier,
) {
    private val mutex = Mutex()

    suspend fun reconcile(): Boolean = mutex.withLock {
        val account = session.userId() ?: return@withLock true
        val revision = notifier.blockRevision
        val alerts = mutableListOf<DirectAlertResponse>()
        val snapshot = fetch(account, alerts)

        currentCoroutineContext().ensureActive()

        if (snapshot == Snapshot.Complete) synchronized(notifier) {
            if (session.userId() == account && notifier.blockRevision == revision) {
                notifier.replace(account, alerts, store)
            }
        }

        snapshot != Snapshot.Retry
    }

    private suspend fun fetch(account: Long, alerts: MutableList<DirectAlertResponse>): Snapshot {
        var after = 0L
        var state = Snapshot.Loading

        while (state == Snapshot.Loading && session.userId() == account) {
            when (val result = conversations().alerts(after)) {
                is ApiResult.Error -> state = if (result.isTransient) Snapshot.Retry else Snapshot.Ignore
                is ApiResult.Success -> {
                    val page = result.data
                    val next = page.nextCursor?.toLongOrNull() ?: 0L
                    state = when {
                        page.items.any { it.invalidFor(account) } -> Snapshot.Ignore
                        page.nextCursor == null -> Snapshot.Complete
                        next <= after -> Snapshot.Retry
                        else -> Snapshot.Loading
                    }

                    alerts += page.items
                    after = next
                }
            }
        }

        return state
    }

    private fun DirectAlertResponse.invalidFor(account: Long) = recipientId != account || messages.isEmpty()

    private enum class Snapshot { Loading, Complete, Ignore, Retry }
}
