package com.novelrealm.mobile.feature.updates.loading

/** How long loaded updates are shown again, on a return to the list, without asking the server, as the library's. */
internal const val UPDATES_FRESH_MILLIS = 60_000L

/**
 * Whether the updates loaded recently enough to skip the request of a return to the list. A pull always asks, and a
 * novel or a chapter opened from the list makes it stale: what was read or bookmarked there changes the list.
 */
class UpdatesFreshness(private val clock: () -> Long = System::currentTimeMillis) {
    private var loadedAt: Long? = null

    val fresh: Boolean get() = loadedAt?.let { clock() - it < UPDATES_FRESH_MILLIS } == true

    fun loaded() {
        loadedAt = clock()
    }

    fun invalidate() {
        loadedAt = null
    }
}
