package com.novelrealm.mobile.core.data.libraryupdate.progress

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PROGRESS_INTERVAL_MS = 500L

internal data class ProgressSnapshot(val titles: List<String>, val done: Int, val total: Int)

/** Send the first change immediately and keep the latest change for the end of each interval. */
internal class ProgressPublisher(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val post: (ProgressSnapshot) -> Unit,
) {
    private var latest: ProgressSnapshot? = null
    private var pending: Job? = null
    private var nextAt = 0L

    @Synchronized
    fun offer(value: ProgressSnapshot) {
        latest = value

        val wait = nextAt - now()

        if (wait <= 0L || value.done >= value.total) {
            publish()
        } else if (pending == null) {
            pending = scope.launch {
                delay(wait)
                flush(coroutineContext[Job])
            }
        }
    }

    @Synchronized
    private fun flush(job: Job?) {
        if (pending === job) publish()
    }

    /** The notification must reflect a privacy change even while a source is waiting on the network. */
    @Synchronized
    fun publish() {
        val value = latest ?: return

        pending?.cancel()
        pending = null
        nextAt = now() + PROGRESS_INTERVAL_MS
        post(value)
    }

    @Synchronized
    fun clear() {
        pending?.cancel()
        pending = null
        latest = null
        nextAt = 0L
    }
}
