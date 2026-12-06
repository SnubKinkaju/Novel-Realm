package com.novelrealm.mobile.app.startup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Long enough for the first frame of a slow phone; a process started for a push or a worker draws none. */
private const val FIRST_FRAME_WAIT_MILLIS = 2_000L

/**
 * The work a launch does not need for its first frame, such as the push and the downloads, which built about ten
 * services and sent a request before the activity even existed: [start] runs on [scope] once the first frame is drawn,
 * or after [timeoutMillis] when no activity draws one.
 */
class DeferredStart(
    private val scope: CoroutineScope,
    private val timeoutMillis: Long = FIRST_FRAME_WAIT_MILLIS,
    private val start: () -> Unit,
) {
    private val firstFrame = CompletableDeferred<Unit>()
    private val started = CompletableDeferred<Unit>()

    fun launch() {
        scope.launch {
            withTimeoutOrNull(timeoutMillis) { firstFrame.await() }
            start()
            started.complete(Unit)
        }
    }

    fun onFirstFrame() {
        firstFrame.complete(Unit)
    }

    /** Runs [block] on [scope] once [start] ran. */
    fun afterStart(block: () -> Unit) {
        scope.launch {
            started.await()
            block()
        }
    }
}
