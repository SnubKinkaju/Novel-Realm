package com.novelrealm.mobile.core.ui.opening

import androidx.navigation3.runtime.NavKey
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi

/** Starts reading what the screen of a route draws first, null for a route whose screen reads nothing ahead. */
fun interface RoutePreparer {
    fun prepare(route: NavKey): Deferred<Any?>?
}

/**
 * What a screen draws first, read off the main thread from the tap that opens it: the back stack pushes the route once
 * it is read, or after a short budget, and the screen's view model takes it as its first state, so that its first
 * frame draws its content rather than an empty box. One route is prepared at a time, the one tapped last.
 */
object RoutePreparation {

    @Volatile private var preparer: RoutePreparer? = null
    private val prepared = AtomicReference<Pair<NavKey, Deferred<Any?>>?>(null)

    fun register(preparer: RoutePreparer?) {
        this.preparer = preparer
        prepared.set(null)
    }

    /** Starts preparing [route]; null when its screen prepares nothing. */
    fun start(route: NavKey): Deferred<Any?>? =
        preparer?.prepare(route)?.also { prepared.set(route to it) }

    /** What was prepared for [route], once and only once it is read; null when it is not ready or failed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun take(route: NavKey): Any? {
        val held = prepared.get()?.takeIf { (key, value) -> key == route && value.isCompleted && !value.isCancelled }
            ?: return null

        prepared.compareAndSet(held, null)

        return runCatching { held.second.getCompleted() }.getOrNull()
    }
}
