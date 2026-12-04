package com.novelrealm.mobile.app.notify.delivery

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * The entry point of Firebase Cloud Messaging, which Android creates itself from the manifest: it reaches the push
 * notifications of the app through the application, which wired them at its start.
 */
class NovelRealmMessagingService : FirebaseMessagingService() {

    private val push: PushComponents?
        get() = (application as? PushComponentsOwner)?.pushComponents

    override fun onMessageReceived(message: RemoteMessage) {
        push?.handler?.onMessage(message.data)
    }

    override fun onNewToken(token: String) {
        push?.onNewToken()
    }

    /** Firebase dropped messages it held too long for this phone: the catch-up asks the server what they were. */
    override fun onDeletedMessages() {
        push?.onMissedMessages()
    }
}
