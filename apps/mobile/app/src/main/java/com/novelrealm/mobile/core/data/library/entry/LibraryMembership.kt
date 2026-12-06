package com.novelrealm.mobile.core.data.library.entry

/**
 * How long the novels of the library are trusted without asking the server: the writes of this app keep them current,
 * so the window only bounds how late a change made on another device, the web site say, shows.
 */
internal const val MEMBERSHIP_FRESH_MILLIS = 5 * 60_000L

/**
 * Which novels the library of the signed-in reader holds, kept in memory so that History and Explore know it without
 * downloading the whole library on each visit. Every repository that adds or removes a novel reports it here. The set
 * belongs to one account: another account, or a session that predates the user id, finds nothing.
 */
class LibraryMembership(private val account: () -> Long?, private val clock: () -> Long = System::currentTimeMillis) {
    private var owner: Long? = null
    private var ids: Set<Long>? = null
    private var loadedAt = 0L
    private var writes = 0L

    /** The novels of the library, or null when they are unknown or too old to trust. */
    @Synchronized
    fun fresh(): Set<Long>? {
        val trusted = owner != null && owner == account() && clock() - loadedAt < MEMBERSHIP_FRESH_MILLIS

        return ids.takeIf { trusted }
    }

    /** Who asked, and the writes so far: a download another account or a later write overtook keeps nothing. */
    data class Mark(val owner: Long?, val writes: Long)

    @Synchronized
    fun mark(): Mark = Mark(account(), writes)

    @Synchronized
    fun loaded(novelIds: Set<Long>, mark: Mark) {
        if (mark != Mark(account(), writes)) return

        ids = novelIds
        owner = mark.owner
        loadedAt = clock()
    }

    @Synchronized
    fun added(novelId: Long) = changed { it + novelId }

    @Synchronized
    fun removed(novelIds: Collection<Long>) = changed { it - novelIds.toSet() }

    // The novels of an account that is no longer signed in are dropped, not changed by another account's write.
    private fun changed(change: (Set<Long>) -> Set<Long>) {
        writes++
        ids = ids?.takeIf { owner == account() }?.let(change)
    }
}
