package com.novelrealm.mobile.core.data.session

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * The changes of account of a store whose switch reads the disk or waits for work to stop, which cannot happen on the
 * thread that ended the session: they run in [scope], one at a time and in the order the session made them. Work of
 * the store asks [startable] before it starts, and stops once [generation] is no longer the one it started in.
 */
class SessionSwitches(scope: CoroutineScope) {

    private val changes = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val waiting = AtomicInteger()

    @Volatile
    var generation = 0
        private set

    /** False while a change waits or runs. */
    private val settled: Boolean get() = waiting.get() == 0

    init {
        scope.launch {
            for (change in changes) {
                try {
                    change()
                } finally {
                    waiting.decrementAndGet()
                }
            }
        }
    }

    /**
     * The generation work may start in, or null while a change waits or runs. It is read before [settled], and [post]
     * counts a change as waiting before it moves the generation: a change posted in between always ends the work.
     */
    fun startable(): Int? {
        val current = generation

        return current.takeIf { settled }
    }

    fun post(change: suspend () -> Unit) {
        waiting.incrementAndGet()
        synchronized(this) { generation++ }
        changes.trySend(change)
    }
}
