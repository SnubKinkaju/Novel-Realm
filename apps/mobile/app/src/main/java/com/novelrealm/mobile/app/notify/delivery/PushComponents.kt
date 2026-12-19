package com.novelrealm.mobile.app.notify.delivery

import android.content.Context
import com.novelrealm.mobile.app.notify.direct.DirectMessageNotifier
import com.novelrealm.mobile.app.notify.direct.DirectPush
import com.novelrealm.mobile.app.notify.direct.MessageDeliveryWorker
import androidx.work.WorkerFactory
import com.novelrealm.mobile.app.notify.catchup.NotificationCatchUp
import com.novelrealm.mobile.app.notify.catchup.NotificationShade
import com.novelrealm.mobile.app.notify.catchup.PushScheduler
import com.novelrealm.mobile.app.notify.catchup.PushWorkerFactory
import com.novelrealm.mobile.app.notify.display.PushMessage
import com.novelrealm.mobile.app.notify.display.PushNotifier
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.app.notify.display.deviceChannels
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.OpenedPushRepository
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.isTransient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the push notifications need of the container, which the application hands over. [sync] takes the server's
 * `sync` push, which says another device of the account pushed: a pull, never a notification.
 */
data class PushSources(
    val session: SessionStore,
    val notifications: NotificationRepository,
    val store: PushStore,
    val devices: PushDeviceRepository,
    val conversations: () -> ConversationRepository,
    val sync: (Map<String, String>) -> Boolean = { false },
)

/**
 * The push notifications of the app, wired by the application from its container once something needs them. The
 * messaging service and the workers, which Android creates itself, reach them through [PushComponentsOwner], as a
 * ViewModel factory reaches the container.
 *
 * [foreground] tells whether an activity is visible, which the application follows from its start.
 */
class PushComponents(
    context: Context,
    sources: PushSources,
    private val scope: CoroutineScope,
    private val foreground: () -> Boolean,
) {

    private val appContext: Context = context
    private val session = sources.session
    private val notifications = sources.notifications
    private val store = sources.store
    private val sync = sources.sync
    private val conversations = sources.conversations
    private val notifier = PushNotifier(appContext)
    private val scheduler = PushScheduler(appContext)
    private val direct = DirectMessageNotifier(appContext)

    val handler = PushHandler(session, store, onChange = ::onPushChange, show = ::deliver)
    val openedPushRepository = OpenedPushRepository(notifications, session, scheduler::retryOpen)

    val workerFactory: WorkerFactory = PushWorkerFactory(
        NotificationCatchUp(notifications, store, session, ::deliver),
        NotificationShade(notifications, notifier::postedIds, notifier::dismissRead, ::reconcileDirect),
        openedPushRepository,
    )

    private val pushSession = PushSession(
        session = session,
        devices = sources.devices,
        channels = { deviceChannels(appContext) },
        onSessionChange = { signedIn ->
            scheduler.followSession(signedIn)

            if (!signedIn) notifier.clearAll()
        },
    )

    // A push can reach the messaging service before the application started the rest: its channel must exist.
    init {
        createPushChannels(appContext)
    }

    fun start() {
        pushSession.start(scope)
        scope.launch {
            notifications.changes.collect { revision ->
                if (revision > 0 && session.isAuthenticated.value) scheduler.reconcileShade()
            }
        }
    }

    private fun deliver(message: PushMessage) = notifier.show(message)

    /** A notification that arrived before deletion can still show the sender's old name. */
    private suspend fun reconcileDirect(): Boolean {
        val account = session.userId() ?: return true
        var complete = true

        for (id in direct.postedConversations()) {
            if (!complete || session.userId() != account) break

            when (val result = conversations().get(id)) {
                is ApiResult.Success -> if (result.data.member.deleted) direct.dismiss(id)
                is ApiResult.Error -> complete = !result.isTransient
            }
        }

        return complete
    }

    private fun onPushChange() {
        scheduler.reconcileShade()
        scope.launch { notifications.refresh() }
    }

    fun onMessage(data: Map<String, String>) {
        when {
            sync(data) -> Unit
            data["payloadType"] != "DIRECT_MESSAGE" -> handler.onMessage(data)
            else -> DirectPush.parse(data, session.userId())?.let(::deliverDirect)
        }
    }

    private fun deliverDirect(push: DirectPush) {
        if (!foreground()) direct.show(push)
        MessageDeliveryWorker.enqueue(appContext, push)
    }

    fun onNewToken() {
        scope.launch { pushSession.onNewToken() }
    }

    fun onMissedMessages() {
        scheduler.catchUp(after = store.highestSeq.value)
    }

    fun onAppVisible() {
        scope.launch {
            if (session.isAuthenticated.value) {
                scheduler.reconcileShade()
                notifications.refresh()
            }

            pushSession.onAppVisible()
        }
    }
}

/** What the application implements, so that the entry points Android creates find the push notifications. */
interface PushComponentsOwner {
    val pushComponents: PushComponents
}
