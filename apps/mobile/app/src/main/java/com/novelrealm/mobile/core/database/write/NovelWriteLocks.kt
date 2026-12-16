package com.novelrealm.mobile.core.database.write

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One lock per novel, held by every writer of its chapter rows: the site's paged list, the server's list, the sync
 * that creates chapters, the link lane and a migration. Two writers of one novel then never interleave their pages,
 * while writers of two novels run side by side. A lock lives only while someone holds or awaits it.
 */
class NovelWriteLocks {

    private val locks = HashMap<Long, Held>()

    suspend fun <T> withLock(novelId: Long, block: suspend () -> T): T {
        val held = synchronized(locks) { locks.getOrPut(novelId, ::Held).also { it.holders++ } }

        try {
            return held.mutex.withLock { block() }
        } finally {
            synchronized(locks) {
                held.holders--

                if (held.holders == 0) locks.remove(novelId)
            }
        }
    }

    /** How many novels have a writer holding or awaiting their lock. */
    fun lockedCount(): Int = synchronized(locks) { locks.size }

    private class Held {
        val mutex = Mutex()
        var holders = 0
    }
}
