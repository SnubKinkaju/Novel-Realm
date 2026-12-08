package com.novelrealm.mobile.app.notify.delivery

import com.novelrealm.mobile.app.notify.display.PushMessage
import com.novelrealm.mobile.app.notify.display.pushMessageOf
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore

/**
 * What a push does on arrival, in the foreground as in the background: shown at once from its data, as Firebase asks
 * of a high-priority message, with no call to the server first. Its seq is kept, which moves the bell of an open app
 * and tells the catch-up where to start.
 */
class PushHandler(
    private val session: SessionStore,
    private val store: PushStore,
    private val onChange: () -> Unit,
    private val show: (PushMessage) -> Unit,
) {

    fun onMessage(data: Map<String, String>) {
        if (!isForTheSignedInUser(data)) return

        if (data["sync"] != "notification-read") {
            val message = pushMessageOf(data) ?: return
            store.recordSeq(message.seq)
            show(message)
        }

        onChange()
    }

    /**
     * A token the server still gives another account, which signed in here before, rings for that account: such a
     * push is dropped. A session opened before the app kept the id of its user takes every push, as before.
     */
    private fun isForTheSignedInUser(data: Map<String, String>): Boolean {
        val userId = session.userId()

        return session.isAuthenticated.value && (userId == null || data["recipientId"]?.toLongOrNull() == userId)
    }
}
