package com.novelrealm.mobile.core.data.syncrun

import java.util.Locale

/** How far ahead of the server's clock a stamp may be before the server lowers it, as the vectors give it. */
const val TOLERANCE_MILLIS = 120_000L

/** A group as the server keeps it: its value, its stamp and the device that set it, null for one it does not know. */
data class Stamped<T>(val value: T, val at: Long, val by: String?)

/**
 * The conflict rules of the sync as the server applies them, the model the tests of the app run against: the rules
 * that `tools/fixtures/sync/sync-vectors.json` gives, which `SyncVectorsGateTest` checks this model against.
 */
object ServerRules {

    /** Whether [incoming] replaces [stored]: a later stamp, or an equal one from the greater device id. */
    fun <T> wins(stored: Stamped<T>?, incoming: Stamped<T>): Boolean = when {
        incoming.at <= 0 -> false
        stored == null -> true
        incoming.at != stored.at -> incoming.at > stored.at
        incoming.value == stored.value -> false
        else -> stored.by == null || lower(incoming.by) > lower(stored.by)
    }

    fun <T> merge(stored: Stamped<T>?, incoming: Stamped<T>): Stamped<T>? =
        if (wins(stored, incoming)) incoming else stored

    /** The library: a later stamp wins, and the earlier date the novel entered it stays while both are in. */
    fun favorite(stored: Stamped<Long?>?, incoming: Stamped<Long?>): Stamped<Long?>? {
        if (!wins(stored, incoming)) return stored

        val kept = stored?.value
        val added = incoming.value

        return if (kept != null && added != null) incoming.copy(value = minOf(kept, added)) else incoming
    }

    /** A reading stamped at or before the clear of its history is cleared, stamped with the clear. */
    fun reading(stored: Stamped<Long?>?, incoming: Stamped<Long?>, clearedAt: Long?): Stamped<Long?>? {
        val cleared = clearedAt != null && incoming.at <= clearedAt
        val bounded = if (cleared) Stamped<Long?>(null, checkNotNull(clearedAt), incoming.by) else incoming

        return merge(stored, bounded)
    }

    /** A stamp too far ahead of the server's clock is lowered to it. */
    fun clamp(at: Long, serverNow: Long): Long = if (at > serverNow + TOLERANCE_MILLIS) serverNow else at

    private fun lower(id: String?): String = id.orEmpty().lowercase(Locale.ROOT)
}
