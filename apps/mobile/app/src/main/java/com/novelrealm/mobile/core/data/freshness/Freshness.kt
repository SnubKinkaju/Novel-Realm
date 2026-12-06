package com.novelrealm.mobile.core.data.freshness

/** How long loaded data is shown again, on a return to its screen, without asking the server. */
const val RETURN_FRESH_MILLIS = 60_000L

/**
 * Whether data loaded within [windowMillis], recently enough to skip the requests of a return to its screen. What may
 * have changed it on the server makes it stale at once, through [invalidate].
 */
class Freshness(
    private val windowMillis: Long = RETURN_FRESH_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var loadedAt: Long? = null

    val fresh: Boolean get() = loadedAt?.let { clock() - it < windowMillis } == true

    fun loaded() {
        loadedAt = clock()
    }

    fun invalidate() {
        loadedAt = null
    }
}
