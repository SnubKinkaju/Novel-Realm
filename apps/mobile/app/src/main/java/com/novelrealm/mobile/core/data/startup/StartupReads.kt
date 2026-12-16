package com.novelrealm.mobile.core.data.startup

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * What the first screens read from the disk, read on [io] as soon as the app starts: the folders, the preferences and
 * the stores the root screen builds. The activity sets its content once they are read, so that no screen of the start
 * reads the disk on the main thread; a launch normally finds them read already. A read that fails is left to its first
 * use, which fails as it would have.
 */
class StartupReads(scope: CoroutineScope, io: CoroutineContext, reads: List<() -> Unit>) {

    private val done: Deferred<Unit> = scope.async(io) { reads.forEach { runCatching(it) } }

    val isDone: Boolean get() = done.isCompleted

    suspend fun await() = done.await()
}
