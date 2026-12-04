package com.novelrealm.mobile.app.notify.delivery

import android.content.Context
import androidx.work.WorkerFactory
import com.novelrealm.mobile.app.notify.catchup.NotificationCatchUp
import com.novelrealm.mobile.app.notify.catchup.PushScheduler
import com.novelrealm.mobile.app.notify.catchup.PushWorkerFactory
import com.novelrealm.mobile.app.notify.display.PushNotifier
import com.novelrealm.mobile.app.notify.display.createPushChannels
import com.novelrealm.mobile.app.notify.display.deviceChannels
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The push notifications of the app, wired once by the application from its container. The messaging service and the
 * workers, which Android creates itself, reach them through [PushComponentsOwner], as a ViewModel factory reaches the
 * container.
 */
class PushComponents(
    context: Context,
    session: SessionStore,
    notifications: NotificationRepository,
    private val store: PushStore,
    devices: PushDeviceRepository,
    private val scope: CoroutineScope,
) {

    private val appContext: Context = context.applicationContext
    private val notifier = PushNotifier(appContext)
    private val scheduler = PushScheduler(appContext)

    val handler = PushHandler(session, store, notifier::show)

    val workerFactory: WorkerFactory =
        PushWorkerFactory(NotificationCatchUp(notifications, store, session, notifier::show))

    private val pushSession = PushSession(
        session = session,
        devices = devices,
        channels = { deviceChannels(appContext) },
        onSessionChange = { signedIn ->
            scheduler.followSession(signedIn)

            if (!signedIn) notifier.clearAll()
        },
    )

    fun start() {
        createPushChannels(appContext)
        pushSession.start(scope)
    }

    fun onNewToken() {
        scope.launch { pushSession.onNewToken() }
    }

    fun onMissedMessages() {
        scheduler.catchUp(after = store.highestSeq.value)
    }

    fun onAppVisible() {
        scope.launch { pushSession.onAppVisible() }
    }
}

/** What the application implements, so that the entry points Android creates find the push notifications. */
interface PushComponentsOwner {
    val pushComponents: PushComponents
}
