package com.novelrealm.mobile.app.notify.delivery

import com.novelrealm.mobile.core.data.notification.DeviceChannels
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The token of this phone follows the session. Each start of the app and each sign-in tell the server the token and
 * the channels the user left on; each end of the session, a sign-out as a 401, deletes the token. [onSessionChange]
 * hands the same moments to what else follows the session: the polling, the shade.
 */
class PushSession(
    private val session: SessionStore,
    private val devices: PushDeviceRepository,
    private val channels: () -> DeviceChannels,
    private val onSessionChange: (signedIn: Boolean) -> Unit,
) {

    fun start(scope: CoroutineScope): Job = scope.launch {
        session.isAuthenticated.collect { signedIn ->
            if (signedIn) devices.register(channels()) else devices.forget()
            onSessionChange(signedIn)
        }
    }

    /** Firebase gave this install a new token, which the server must know to reach it. */
    suspend fun onNewToken() {
        if (session.isAuthenticated.value) devices.register(channels())
    }

    /** Back in the app, perhaps from the settings of Android: the server learns of a channel the user turned off. */
    suspend fun onAppVisible() {
        if (session.isAuthenticated.value) devices.register(channels(), onlyIfChanged = true)
    }
}
