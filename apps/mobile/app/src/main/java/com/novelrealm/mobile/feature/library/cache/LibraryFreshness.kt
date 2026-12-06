package com.novelrealm.mobile.feature.library.cache

/** How long a loaded library is shown again, on a return to its tab, without asking the server. */
internal const val LIBRARY_FRESH_MILLIS = 60_000L

/**
 * Whether the library loaded recently enough to skip the requests of a return to its tab. A pull, a change to the
 * shelves or a new notification, which may announce new chapters, makes it stale at once.
 */
internal class LibraryFreshness(private val clock: () -> Long = System::currentTimeMillis) {
    private var loadedAt: Long? = null

    val fresh: Boolean get() = loadedAt?.let { clock() - it < LIBRARY_FRESH_MILLIS } == true

    fun loaded() {
        loadedAt = clock()
    }

    fun invalidate() {
        loadedAt = null
    }
}
