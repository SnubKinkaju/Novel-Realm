package com.novelrealm.mobile.core.data.syncprofile

import com.novelrealm.mobile.core.database.profile.ProfileDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield

/**
 * The writes a screen leaves to finish after it is gone, such as the reader's last position and reading time, queued
 * in order. The switch of profile drains them first and holds the queue until the other profile is open, so that each
 * lands in the file of the profile it was made in; one made for a profile that closed since is dropped rather than
 * written into the next, under the ids of the other file.
 */
class ProfileWrites(private val profiles: ProfileDatabase, private val scope: CoroutineScope) {

    private val queue = Mutex()

    /** The generation of the profile open now, which a screen takes as it opens to name where its writes belong. */
    fun generation(): Long? = profiles.session.value?.generation

    /** Queues [write] for the profile open now. */
    fun launch(write: suspend () -> Unit): Job = launch(generation(), write)

    /**
     * Queues [write] for the profile of [generation]: it runs only while that profile is still open. The lock is taken
     * where [launch] is called, which keeps the order; the write itself runs on the scope's dispatcher, never on the
     * caller's thread.
     */
    fun launch(generation: Long?, write: suspend () -> Unit): Job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            queue.withLock {
                yield()

                if (generation != null && profiles.isCurrent(generation)) write()
            }
        }

    /** Waits for every write queued before, then runs [block] while no queued write runs. */
    suspend fun <T> drainThen(block: suspend () -> T): T = queue.withLock { block() }
}
